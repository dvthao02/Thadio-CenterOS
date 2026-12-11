package com.classos.support;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.MountableFile;

import com.classos.platform.migration.PlatformMigrator;

/**
 * PostgreSQL thật dùng chung cho mọi test tích hợp trong một lần chạy (khởi động một lần, Ryuk dọn khi JVM thoát).
 * Dùng chính script tạo role của môi trường local rồi chạy migration platform, nên test thấy đúng role và quyền thật.
 * Mật khẩu dưới đây chỉ là dữ liệu giả của test, không phải secret.
 */
public final class TestPostgres {

	public static final String DB = "classos_db";
	public static final String MIGRATION_USER = "classos_migration";
	public static final String PLATFORM_USER = "classos_platform";
	public static final String TENANT_USER = "classos_tenant";
	public static final String MIGRATION_PW = "test-migration-pw";
	public static final String PLATFORM_PW = "test-platform-pw";
	public static final String TENANT_PW = "test-tenant-pw";

	private static final PostgreSQLContainer CONTAINER = new PostgreSQLContainer("postgres:18.7-alpine")
			.withDatabaseName(DB)
			.withUsername("test_admin")
			.withPassword("test-admin-pw")
			.withEnv("CLASSOS_DB_MIGRATION_PASSWORD", MIGRATION_PW)
			.withEnv("CLASSOS_DB_PLATFORM_PASSWORD", PLATFORM_PW)
			.withEnv("CLASSOS_DB_TENANT_PASSWORD", TENANT_PW)
			.withCopyFileToContainer(
					MountableFile.forHostPath(
							Path.of("..", "infra", "postgres", "init", "01-roles-and-schemas.sh").toAbsolutePath().normalize(), 0755),
					"/docker-entrypoint-initdb.d/01-roles-and-schemas.sh");

	static {
		CONTAINER.start();
		PlatformMigrator.migrate(CONTAINER.getJdbcUrl(), MIGRATION_USER, MIGRATION_PW);
	}

	private TestPostgres() {
	}

	public static String jdbcUrl() {
		return CONTAINER.getJdbcUrl();
	}

	public static String containerId() {
		return CONTAINER.getContainerId();
	}

	/** Mục lục của một tệp pg_dump dạng custom, đọc bằng pg_restore trong container: chứng minh tệp đọc được. */
	public static String listDump(Path dump) throws Exception {
		CONTAINER.copyFileToContainer(MountableFile.forHostPath(dump), "/tmp/listed.dump");
		var result = CONTAINER.execInContainer("pg_restore", "--list", "/tmp/listed.dump");
		if (result.getExitCode() != 0) {
			throw new IllegalStateException(result.getStderr());
		}
		return result.getStdout();
	}

	public static Connection connect(String user, String password) throws SQLException {
		return DriverManager.getConnection(CONTAINER.getJdbcUrl(), user, password);
	}

	/** Xóa tài khoản, thông tin đăng nhập và phiên giữa các test (đúng thứ tự khóa ngoại). */
	public static void clearIdentity() throws SQLException {
		try (Connection connection = connect(MIGRATION_USER, MIGRATION_PW);
				java.sql.Statement statement = connection.createStatement()) {
			statement.executeUpdate("DELETE FROM platform.audit_events");
			statement.executeUpdate("DELETE FROM platform.membership_tenant_roles");
			statement.executeUpdate("DELETE FROM platform.tenant_role_permissions");
			statement.executeUpdate("DELETE FROM platform.tenant_roles");
			statement.executeUpdate("DELETE FROM platform.membership_roles");
			statement.executeUpdate("DELETE FROM platform.memberships");
			statement.executeUpdate("DELETE FROM platform.user_staff_roles");
			statement.executeUpdate("DELETE FROM platform.staff_role_permissions");
			statement.executeUpdate("DELETE FROM platform.staff_roles");
			statement.executeUpdate("DELETE FROM platform.user_platform_roles");
			statement.executeUpdate("DELETE FROM platform.sessions");
			statement.executeUpdate("DELETE FROM platform.user_mfa_recovery_codes");
			statement.executeUpdate("DELETE FROM platform.user_mfa");
			statement.executeUpdate("DELETE FROM platform.password_links");
			statement.executeUpdate("DELETE FROM platform.credentials");
			statement.executeUpdate("DELETE FROM platform.users");
		}
	}

	/** Xóa membership và gán role (giữ nguyên user, tenant) để lặp lại một kịch bản trong cùng một test. */
	public static void clearIdentityMemberships() throws SQLException {
		execute("DELETE FROM platform.membership_tenant_roles");
		execute("DELETE FROM platform.membership_roles");
		execute("DELETE FROM platform.memberships");
	}

	/** Chạy một câu lệnh bằng role migration (để dựng hoặc chỉnh dữ liệu test mà runtime không được phép làm). */
	public static void execute(String sql, Object... params) throws SQLException {
		try (Connection connection = connect(MIGRATION_USER, MIGRATION_PW);
				java.sql.PreparedStatement statement = connection.prepareStatement(sql)) {
			bind(statement, params);
			statement.executeUpdate();
		}
	}

	/** Đọc một giá trị đơn (cột đầu của dòng đầu tiên) bằng role migration. */
	public static Object scalar(String sql, Object... params) throws SQLException {
		try (Connection connection = connect(MIGRATION_USER, MIGRATION_PW);
				java.sql.PreparedStatement statement = connection.prepareStatement(sql)) {
			bind(statement, params);
			try (java.sql.ResultSet rows = statement.executeQuery()) {
				return rows.next() ? rows.getObject(1) : null;
			}
		}
	}

	private static void bind(java.sql.PreparedStatement statement, Object... params) throws SQLException {
		for (int i = 0; i < params.length; i++) {
			statement.setObject(i + 1, params[i]);
		}
	}

	/** Xóa dữ liệu tenant giữa các test (role runtime không có quyền DELETE nên dùng role migration). */
	public static void clearTenants() throws SQLException {
		try (Connection connection = connect(MIGRATION_USER, MIGRATION_PW);
				java.sql.Statement statement = connection.createStatement()) {
			statement.executeUpdate("DELETE FROM platform.audit_events");
			statement.executeUpdate("DELETE FROM platform.provision_jobs");
			statement.executeUpdate("DELETE FROM platform.tenant_schema_states");
			statement.executeUpdate("DELETE FROM platform.worker_heartbeats");
			statement.executeUpdate("DELETE FROM platform.saas_payments");
			statement.executeUpdate("DELETE FROM platform.backup_runs");
			statement.executeUpdate("DELETE FROM platform.care_notes");
			statement.executeUpdate("DELETE FROM platform.renewal_reminders");
			statement.executeUpdate("DELETE FROM platform.registration_requests");
			statement.executeUpdate("DELETE FROM platform.announcements");
			statement.executeUpdate("DELETE FROM platform.support_notes");
			statement.executeUpdate("DELETE FROM platform.support_cases");
			statement.executeUpdate("DELETE FROM platform.subscriptions");
			statement.executeUpdate("DELETE FROM platform.tenant_role_changes");
			statement.executeUpdate("DELETE FROM platform.tenant_role_versions");
			statement.executeUpdate("DELETE FROM platform.password_links WHERE tenant_id IS NOT NULL");
			// Membership tham chiếu tenant bằng khóa ngoại nên phải xóa trước.
			statement.executeUpdate("DELETE FROM platform.membership_tenant_roles");
			statement.executeUpdate("DELETE FROM platform.tenant_role_permissions");
			statement.executeUpdate("DELETE FROM platform.tenant_roles");
			statement.executeUpdate("DELETE FROM platform.membership_roles");
			statement.executeUpdate("DELETE FROM platform.memberships");
			statement.executeUpdate("DELETE FROM platform.tenants");
		}
		dropTenantSchemas();
	}

	/** Xóa các schema tenant thật do test tạo (tên tn + 6 ký tự), để các test không dính dữ liệu của nhau. */
	public static void dropTenantSchemas() throws SQLException {
		java.util.List<String> names = new java.util.ArrayList<>();
		try (Connection connection = connect(MIGRATION_USER, MIGRATION_PW);
				java.sql.Statement statement = connection.createStatement();
				java.sql.ResultSet rows = statement.executeQuery("SELECT nspname FROM pg_namespace WHERE nspname ~ '^tn[a-z0-9]{6}$'")) {
			while (rows.next()) {
				names.add(rows.getString(1));
			}
		}
		try (Connection connection = connect(MIGRATION_USER, MIGRATION_PW);
				java.sql.Statement statement = connection.createStatement()) {
			for (String name : names) {
				statement.executeUpdate("DROP SCHEMA \"" + name + "\" CASCADE");
			}
		}
	}

}
