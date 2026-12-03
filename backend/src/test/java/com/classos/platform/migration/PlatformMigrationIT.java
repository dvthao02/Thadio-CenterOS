package com.classos.platform.migration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import static com.classos.support.TestPostgres.MIGRATION_PW;
import static com.classos.support.TestPostgres.MIGRATION_USER;
import static com.classos.support.TestPostgres.PLATFORM_PW;
import static com.classos.support.TestPostgres.PLATFORM_USER;
import static com.classos.support.TestPostgres.TENANT_PW;
import static com.classos.support.TestPostgres.TENANT_USER;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import org.flywaydb.core.api.output.MigrateResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.classos.support.TestPostgres;

/**
 * Kiểm thử migration platform trên PostgreSQL thật (container dùng chung, xem {@link TestPostgres}),
 * dựng bằng chính script tạo role của môi trường local.
 */
class PlatformMigrationIT {

	private static final String INSUFFICIENT_PRIVILEGE = "42501";
	private static final String CHECK_VIOLATION = "23514";
	private static final String UNIQUE_VIOLATION = "23505";

	@BeforeEach
	void clearTenants() throws SQLException {
		TestPostgres.clearTenants();
	}

	@Test
	@DisplayName("Migration tạo bảng tenants và lịch sử Flyway trong schema platform, không tạo gì ở public")
	void shouldCreateTenantsAndHistoryInPlatformSchemaWhenMigrated() throws SQLException {
		try (Connection connection = connect(MIGRATION_USER, MIGRATION_PW)) {
			assertThat(tableExists(connection, "platform", "tenants")).isTrue();
			assertThat(tableExists(connection, "platform", "flyway_schema_history")).isTrue();
			assertThat(tableExists(connection, "public", "tenants")).isFalse();
			assertThat(tableExists(connection, "public", "flyway_schema_history")).isFalse();
		}
	}

	@Test
	@DisplayName("Chạy migration lần hai không áp dụng thêm migration nào")
	void shouldApplyNothingWhenMigratedTwice() {
		MigrateResult result = PlatformMigrator.migrate(TestPostgres.jdbcUrl(), MIGRATION_USER, MIGRATION_PW);

		assertThat(result.migrationsExecuted).isZero();
	}

	@Test
	@DisplayName("Role platform thêm và đọc được tenant")
	void shouldAllowPlatformRoleToInsertAndReadTenants() throws SQLException {
		insertTenant(PLATFORM_USER, PLATFORM_PW, "lop-toan-co-a", "tnabc123", "PROVISIONING");

		try (Connection connection = connect(PLATFORM_USER, PLATFORM_PW);
				PreparedStatement statement = connection.prepareStatement(
						"SELECT status, version FROM platform.tenants WHERE schema_name = ?")) {
			statement.setString(1, "tnabc123");
			try (ResultSet rows = statement.executeQuery()) {
				assertThat(rows.next()).isTrue();
				assertThat(rows.getString("status")).isEqualTo("PROVISIONING");
				assertThat(rows.getLong("version")).isZero();
			}
		}
	}

	@Test
	@DisplayName("Role platform sửa được trạng thái tenant")
	void shouldAllowPlatformRoleToUpdateStatus() throws SQLException {
		insertTenant(PLATFORM_USER, PLATFORM_PW, "lop-toan-co-b", "tnabc124", "PROVISIONING");

		try (Connection connection = connect(PLATFORM_USER, PLATFORM_PW);
				Statement statement = connection.createStatement()) {
			int updated = statement.executeUpdate(
					"UPDATE platform.tenants SET status = 'ACTIVE', version = version + 1 WHERE schema_name = 'tnabc124'");
			assertThat(updated).isEqualTo(1);
		}
	}

	@Test
	@DisplayName("schema_name sai định dạng bị CHECK từ chối")
	void shouldRejectInvalidSchemaNameFormat() {
		assertThatThrownBy(() -> insertTenant(PLATFORM_USER, PLATFORM_PW, "lop-a", "tenant_abc", "ACTIVE"))
				.isInstanceOfSatisfying(SQLException.class, e -> assertThat(e.getSQLState()).isEqualTo(CHECK_VIOLATION));
		assertThatThrownBy(() -> insertTenant(PLATFORM_USER, PLATFORM_PW, "lop-b", "TNABC123", "ACTIVE"))
				.isInstanceOfSatisfying(SQLException.class, e -> assertThat(e.getSQLState()).isEqualTo(CHECK_VIOLATION));
	}

	@Test
	@DisplayName("status không hợp lệ bị CHECK từ chối")
	void shouldRejectUnknownStatus() {
		assertThatThrownBy(() -> insertTenant(PLATFORM_USER, PLATFORM_PW, "lop-c", "tnabc125", "DELETED"))
				.isInstanceOfSatisfying(SQLException.class, e -> assertThat(e.getSQLState()).isEqualTo(CHECK_VIOLATION));
	}

	@Test
	@DisplayName("schema_name trùng bị UNIQUE từ chối")
	void shouldRejectDuplicateSchemaName() throws SQLException {
		insertTenant(PLATFORM_USER, PLATFORM_PW, "lop-d", "tnabc126", "ACTIVE");

		assertThatThrownBy(() -> insertTenant(PLATFORM_USER, PLATFORM_PW, "lop-e", "tnabc126", "ACTIVE"))
				.isInstanceOfSatisfying(SQLException.class, e -> assertThat(e.getSQLState()).isEqualTo(UNIQUE_VIOLATION));
	}

	@Test
	@DisplayName("Role platform không đổi được schema_name (bất biến)")
	void shouldDenyUpdatingSchemaNameForPlatformRole() throws SQLException {
		insertTenant(PLATFORM_USER, PLATFORM_PW, "lop-f", "tnabc127", "ACTIVE");

		assertSqlState(PLATFORM_USER, PLATFORM_PW,
				"UPDATE platform.tenants SET schema_name = 'tnzzz999' WHERE schema_name = 'tnabc127'",
				INSUFFICIENT_PRIVILEGE);
	}

	@Test
	@DisplayName("Role platform không có quyền DDL và không xóa dữ liệu")
	void shouldDenyDdlAndDeleteForPlatformRole() throws SQLException {
		insertTenant(PLATFORM_USER, PLATFORM_PW, "lop-g", "tnabc128", "ACTIVE");

		assertSqlState(PLATFORM_USER, PLATFORM_PW, "CREATE TABLE platform.should_fail (id int)", INSUFFICIENT_PRIVILEGE);
		assertSqlState(PLATFORM_USER, PLATFORM_PW, "DROP TABLE platform.tenants", INSUFFICIENT_PRIVILEGE);
		assertSqlState(PLATFORM_USER, PLATFORM_PW, "ALTER TABLE platform.tenants ADD COLUMN x int", INSUFFICIENT_PRIVILEGE);
		assertSqlState(PLATFORM_USER, PLATFORM_PW, "DELETE FROM platform.tenants", INSUFFICIENT_PRIVILEGE);
	}

	@Test
	@DisplayName("Role runtime không tạo được đối tượng ở public và không tạo được bảng tạm")
	void shouldDenyPublicSchemaAndTempTablesForRuntimeRoles() {
		for (String[] role : new String[][] { { PLATFORM_USER, PLATFORM_PW }, { TENANT_USER, TENANT_PW } }) {
			assertSqlState(role[0], role[1], "CREATE TABLE public.should_fail (id int)", INSUFFICIENT_PRIVILEGE);
			assertSqlState(role[0], role[1], "CREATE TEMP TABLE should_fail (id int)", INSUFFICIENT_PRIVILEGE);
		}
	}

	@Test
	@DisplayName("Role tenant không đọc được platform.tenants")
	void shouldDenyTenantRoleReadingPlatformTenants() {
		assertSqlState(TENANT_USER, TENANT_PW, "SELECT * FROM platform.tenants", INSUFFICIENT_PRIVILEGE);
	}

	private static Connection connect(String user, String password) throws SQLException {
		return TestPostgres.connect(user, password);
	}

	private static void insertTenant(String user, String password, String slug, String schemaName, String status)
			throws SQLException {
		try (Connection connection = connect(user, password);
				PreparedStatement statement = connection.prepareStatement(
						"INSERT INTO platform.tenants (slug, name, schema_name, status) VALUES (?, ?, ?, ?)")) {
			statement.setString(1, slug);
			statement.setString(2, slug);
			statement.setString(3, schemaName);
			statement.setString(4, status);
			statement.executeUpdate();
		}
	}

	private static boolean tableExists(Connection connection, String schema, String table) throws SQLException {
		try (PreparedStatement statement = connection.prepareStatement(
				"SELECT 1 FROM information_schema.tables WHERE table_schema = ? AND table_name = ?")) {
			statement.setString(1, schema);
			statement.setString(2, table);
			try (ResultSet rows = statement.executeQuery()) {
				return rows.next();
			}
		}
	}

	private static void assertSqlState(String user, String password, String sql, String expectedSqlState) {
		assertThatThrownBy(() -> {
			try (Connection connection = connect(user, password);
					Statement statement = connection.createStatement()) {
				statement.execute(sql);
			}
		}).as("câu lệnh phải bị từ chối: %s (role %s)", sql, user)
				.isInstanceOfSatisfying(SQLException.class, e -> assertThat(e.getSQLState()).isEqualTo(expectedSqlState));
	}

}
