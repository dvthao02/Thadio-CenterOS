package com.classos.platform.provisioning;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.UUID;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.MigrationInfo;
import org.flywaydb.core.api.MigrationInfoService;
import org.flywaydb.core.api.MigrationState;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Phần DDL của việc tạo tenant, chạy bằng credential {@code classos_migration} (không phải pool runtime).
 * Mọi bước đều idempotent nên chạy lại sau lỗi hoặc sau khi worker chết giữa chừng là an toàn; không bao giờ xóa schema.
 *
 * <p>Chỉ tồn tại khi {@code classos.provisioning.enabled=true} (profile {@code provision-worker}), nên API runtime
 * không bao giờ giữ credential DDL.
 */
@Component
@ConditionalOnProperty(prefix = "classos.provisioning", name = "enabled", havingValue = "true")
class TenantSchemaProvisioner {

	private static final Logger log = LoggerFactory.getLogger(TenantSchemaProvisioner.class);

	static final String TENANT_RUNTIME_ROLE = "classos_tenant";
	static final String PLATFORM_RUNTIME_ROLE = "classos_platform";
	private static final String HISTORY_TABLE = "flyway_schema_history";

	private final String jdbcUrl;
	private final String migrationUser;
	private final String migrationPassword;
	private final ProvisioningProperties properties;

	TenantSchemaProvisioner(
			@Value("${classos.db.url}") String jdbcUrl,
			@Value("${classos.db.migration-user}") String migrationUser,
			@Value("${classos.db.migration-password}") String migrationPassword,
			ProvisioningProperties properties) {
		this.jdbcUrl = jdbcUrl;
		this.migrationUser = migrationUser;
		this.migrationPassword = migrationPassword;
		this.properties = properties;
	}

	/**
	 * Tạo (hoặc hoàn tất) schema của tenant. Trả khi schema đã sẵn sàng và qua kiểm tra; ném {@link ProvisioningException}
	 * với mã lỗi cố định nếu không.
	 *
	 * @return phiên bản migration của schema sau khi xong
	 */
	String provision(UUID tenantId, String schemaName) {
		String quoted = TenantSchemaName.quoted(schemaName);
		try (Connection connection = DriverManager.getConnection(jdbcUrl, migrationUser, migrationPassword)) {
			connection.setAutoCommit(true);
			// Khóa theo tenant trên chính kết nối DDL (tự nhả khi đóng kết nối): lớp bảo vệ thứ ba sau unique job-mở và SKIP LOCKED,
			// phòng trường hợp job quá hạn bị nhận lại trong lúc worker cũ vẫn đang chạy.
			acquireTenantLock(connection, tenantId);
			ensureSchema(connection, schemaName, quoted);
			grantRuntimeAccess(connection, quoted);
			migrate(schemaName);
			// Flyway tạo bảng lịch sử sau khi đã đặt quyền mặc định, nên bảng này cũng bị cấp DML: thu lại, runtime không được sửa lịch sử migration.
			execute(connection, "REVOKE ALL ON TABLE " + quoted + "." + HISTORY_TABLE + " FROM " + TENANT_RUNTIME_ROLE);
			return verify(connection, schemaName, quoted);
		}
		catch (ProvisioningException ex) {
			throw ex;
		}
		catch (SQLException ex) {
			throw new ProvisioningException(ProvisionErrorCode.UNEXPECTED, "Lỗi cơ sở dữ liệu khi tạo schema", ex);
		}
	}

	/**
	 * Áp migration mới cho schema tenant đã có (ADR-016 nợ, TASK-014). Dùng cùng khóa với {@link #provision} nên không chạy
	 * song song với việc tạo schema; schema phải do hệ thống tạo (có lịch sử Flyway), nếu không thì từ chối. Kiểm tra sau cùng
	 * như khi tạo mới.
	 */
	String migrateExisting(UUID tenantId, String schemaName) {
		String quoted = TenantSchemaName.quoted(schemaName);
		try (Connection connection = DriverManager.getConnection(jdbcUrl, migrationUser, migrationPassword)) {
			connection.setAutoCommit(true);
			acquireTenantLock(connection, tenantId);
			if (!scalarBoolean(connection, "SELECT to_regclass(?) IS NOT NULL", quoted + "." + HISTORY_TABLE)) {
				throw new ProvisioningException(ProvisionErrorCode.SCHEMA_CONFLICT, "Schema chưa được tạo bởi hệ thống; không migrate.");
			}
			migrate(schemaName);
			return verify(connection, schemaName, quoted);
		}
		catch (ProvisioningException ex) {
			throw ex;
		}
		catch (SQLException ex) {
			throw new ProvisioningException(ProvisionErrorCode.UNEXPECTED, "Lỗi cơ sở dữ liệu khi migrate schema", ex);
		}
	}

	/** Chỉ đọc: phiên bản migration cao nhất đã áp trong schema. Không tạo hay sửa gì. */
	String currentVersion(String schemaName) {
		String quoted = TenantSchemaName.quoted(schemaName);
		try (Connection connection = DriverManager.getConnection(jdbcUrl, migrationUser, migrationPassword)) {
			if (!scalarBoolean(connection, "SELECT to_regclass(?) IS NOT NULL", quoted + "." + HISTORY_TABLE)) {
				throw new ProvisioningException(ProvisionErrorCode.SCHEMA_CONFLICT, "Schema chưa được tạo bởi hệ thống.");
			}
			MigrationInfo current = flyway(schemaName).info().current();
			if (current == null) {
				throw failed("Schema chưa áp migration nào.");
			}
			return current.getVersion().getVersion();
		}
		catch (SQLException ex) {
			throw new ProvisioningException(ProvisionErrorCode.UNEXPECTED, "Lỗi cơ sở dữ liệu khi đọc phiên bản schema", ex);
		}
	}

	private void acquireTenantLock(Connection connection, UUID tenantId) throws SQLException {
		try (Statement statement = connection.createStatement()) {
			// Không chờ vô hạn nếu có việc treo.
			statement.execute("SET statement_timeout = '120s'");
		}
		try (PreparedStatement statement = connection.prepareStatement("SELECT pg_advisory_lock(hashtextextended(?, 0))")) {
			statement.setString(1, "provision:" + tenantId);
			statement.execute();
		}
		try (Statement statement = connection.createStatement()) {
			statement.execute("RESET statement_timeout");
		}
	}

	private void ensureSchema(Connection connection, String schemaName, String quoted) throws SQLException {
		boolean exists;
		boolean ownedByUs = false;
		try (PreparedStatement statement = connection.prepareStatement(
				"SELECT n.nspowner = (SELECT oid FROM pg_roles WHERE rolname = current_user) FROM pg_namespace n WHERE n.nspname = ?")) {
			statement.setString(1, schemaName);
			try (ResultSet rows = statement.executeQuery()) {
				exists = rows.next();
				if (exists) {
					ownedByUs = rows.getBoolean(1);
				}
			}
		}
		if (!exists) {
			execute(connection, "CREATE SCHEMA " + quoted + " AUTHORIZATION " + migrationUser());
			return;
		}
		// Schema đã có: chỉ chấp nhận nếu chính hệ thống tạo (chủ sở hữu đúng) và hoặc đã có lịch sử Flyway hoặc còn trống.
		boolean hasHistory = scalarBoolean(connection,
				"SELECT to_regclass(?) IS NOT NULL", quoted + "." + HISTORY_TABLE);
		boolean hasObjects = scalarBoolean(connection,
				"SELECT EXISTS (SELECT 1 FROM pg_class c JOIN pg_namespace n ON n.oid = c.relnamespace WHERE n.nspname = ?)", schemaName);
		if (!ownedByUs || (!hasHistory && hasObjects)) {
			throw new ProvisioningException(ProvisionErrorCode.SCHEMA_CONFLICT,
					"Schema đã tồn tại nhưng không do hệ thống tạo; không can thiệp.");
		}
		log.info("Schema tenant đã tồn tại, tiếp tục các bước còn lại");
	}

	private void grantRuntimeAccess(Connection connection, String quoted) throws SQLException {
		execute(connection, "REVOKE ALL ON SCHEMA " + quoted + " FROM PUBLIC");
		execute(connection, "GRANT USAGE ON SCHEMA " + quoted + " TO " + TENANT_RUNTIME_ROLE);
		// Quyền mặc định cho bảng do role migration tạo sau này trong schema này (bao gồm migration của các task sau).
		execute(connection, "ALTER DEFAULT PRIVILEGES IN SCHEMA " + quoted
				+ " GRANT SELECT, INSERT, UPDATE, DELETE ON TABLES TO " + TENANT_RUNTIME_ROLE);
	}

	private void migrate(String schemaName) {
		try {
			Flyway flyway = flyway(schemaName);
			flyway.migrate();
		}
		catch (RuntimeException ex) {
			throw new ProvisioningException(ProvisionErrorCode.MIGRATION_FAILED, "Migration tenant thất bại", ex);
		}
	}

	private Flyway flyway(String schemaName) {
		return Flyway.configure()
				.dataSource(jdbcUrl, migrationUser, migrationPassword)
				.schemas(schemaName)
				.defaultSchema(schemaName)
				// Schema đã tạo tường minh ở trên (đúng chủ sở hữu và quyền); Flyway không được tự tạo.
				.createSchemas(false)
				.locations(properties.tenantMigrationLocation().split(","))
				.validateOnMigrate(true)
				.cleanDisabled(true)
				.load();
	}

	/** Kiểm tra sau cùng: chỉ khi tất cả đạt, tenant mới được chuyển ACTIVE. */
	private String verify(Connection connection, String schemaName, String quoted) throws SQLException {
		MigrationInfoService info = flyway(schemaName).info();
		if (info.pending().length > 0 || info.current() == null) {
			throw failed("Còn migration chưa áp dụng.");
		}
		for (MigrationInfo migration : info.all()) {
			if (migration.getState() != MigrationState.SUCCESS) {
				throw failed("Có migration không ở trạng thái thành công.");
			}
		}
		require(connection, "SELECT count(*) = 1 FROM " + quoted + ".branches WHERE is_default", "Phải có đúng một chi nhánh mặc định.");
		require(connection, "SELECT has_schema_privilege('" + TENANT_RUNTIME_ROLE + "', ?, 'USAGE')", schemaName,
				"Role tenant thiếu quyền dùng schema.");
		require(connection, "SELECT NOT has_schema_privilege('" + TENANT_RUNTIME_ROLE + "', ?, 'CREATE')", schemaName,
				"Role tenant không được tạo đối tượng trong schema.");
		require(connection, "SELECT NOT has_schema_privilege('" + PLATFORM_RUNTIME_ROLE + "', ?, 'USAGE')", schemaName,
				"Role platform không được dùng schema tenant.");
		for (String privilege : new String[] { "SELECT", "INSERT", "UPDATE", "DELETE" }) {
			require(connection, "SELECT has_table_privilege('" + TENANT_RUNTIME_ROLE + "', ?, '" + privilege + "')",
					quoted + ".branches", "Role tenant thiếu quyền " + privilege + " trên bảng nghiệp vụ.");
		}
		require(connection, "SELECT NOT has_table_privilege('" + TENANT_RUNTIME_ROLE + "', ?, 'SELECT, INSERT, UPDATE, DELETE')",
				quoted + "." + HISTORY_TABLE, "Role tenant không được đụng vào lịch sử migration.");
		return info.current().getVersion().getVersion();
	}

	private static void require(Connection connection, String sql, String message) throws SQLException {
		try (Statement statement = connection.createStatement(); ResultSet rows = statement.executeQuery(sql)) {
			if (!rows.next() || !rows.getBoolean(1)) {
				throw failed(message);
			}
		}
	}

	private static void require(Connection connection, String sql, String parameter, String message) throws SQLException {
		if (!scalarBoolean(connection, sql, parameter)) {
			throw failed(message);
		}
	}

	private static ProvisioningException failed(String message) {
		return new ProvisioningException(ProvisionErrorCode.VERIFICATION_FAILED, message);
	}

	private static boolean scalarBoolean(Connection connection, String sql, String parameter) throws SQLException {
		try (PreparedStatement statement = connection.prepareStatement(sql)) {
			statement.setString(1, parameter);
			try (ResultSet rows = statement.executeQuery()) {
				return rows.next() && rows.getBoolean(1);
			}
		}
	}

	private static void execute(Connection connection, String sql) throws SQLException {
		try (Statement statement = connection.createStatement()) {
			statement.execute(sql);
		}
	}

	private String migrationUser() {
		// Tên role migration là định danh cấu hình của hệ thống (không phải đầu vào người dùng); vẫn chặn ký tự lạ.
		if (!migrationUser.matches("^[a-z_][a-z0-9_]*$")) {
			throw new ProvisioningException(ProvisionErrorCode.UNEXPECTED, "Tên role migration không hợp lệ.");
		}
		return "\"" + migrationUser + "\"";
	}

}
