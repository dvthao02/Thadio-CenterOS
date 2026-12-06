package com.classos.tenancy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.classos.support.AbstractTenantIT;
import com.classos.support.TestPostgres;

/**
 * TASK-012, SEC-006 và rủi ro đã ghi ở AGENTS.md §6.3: nhìn từ góc kẻ tấn công đã có khả năng chạy SQL tùy ý bằng role runtime
 * tenant (ví dụ SQL injection hoặc mapper viết sai). Test này đo CHÍNH XÁC role đó làm được gì và không làm được gì,
 * để ranh giới cô lập được ghi nhận bằng bằng chứng chứ không bằng giả định.
 */
class TenantRoleAdversarialIT extends AbstractTenantIT {

	private ProvisionedTenant a;
	private ProvisionedTenant b;

	@BeforeEach
	void setUp() throws SQLException {
		TestPostgres.clearIdentity();
		TestPostgres.clearTenants();
		a = provisionTenant("to-chuc-a", "chu.a@example.com");
		b = provisionTenant("to-chuc-b", "chu.b@example.com");
		insertBranch(b, SAME_ID, "Bí mật của B");
	}

	@Test
	@DisplayName("RỦI RO ĐÃ BIẾT: role tenant đọc và ghi được schema của tenant khác nếu SQL ghi tên schema tường minh (schema không phải ranh giới cứng)")
	void shouldDocumentThatTenantRoleCanCrossSchemaWhenSqlNamesTheSchema() throws SQLException {
		try (Connection connection = tenantConnection(); Statement statement = connection.createStatement()) {
			ResultSet read = statement.executeQuery("SELECT name FROM \"" + b.schema() + "\".branches WHERE id = '" + SAME_ID + "'");
			assertThat(read.next()).as("nếu test này đỏ: ranh giới đã được siết, cập nhật ADR-019 và test").isTrue();
			assertThat(read.getString(1)).isEqualTo("Bí mật của B");
			assertThat(statement.executeUpdate("UPDATE \"" + b.schema() + "\".branches SET name = 'bị sửa' WHERE id = '" + SAME_ID + "'")).isEqualTo(1);
		}
		// Biện pháp bù đắp nằm ở TenantMapperSqlGuardTest: mapper nghiệp vụ không được viết tên schema tường minh.
	}

	@Test
	@DisplayName("Role tenant không đổi được sang role khác, không tự nâng quyền")
	void shouldNotBeAbleToEscalateRole() throws SQLException {
		try (Connection connection = tenantConnection(); Statement statement = connection.createStatement()) {
			for (String sql : new String[] {
					"SET ROLE classos_migration",
					"SET ROLE classos_platform",
					"SET SESSION AUTHORIZATION classos_migration",
					"ALTER ROLE classos_tenant SUPERUSER",
					"ALTER ROLE classos_tenant CREATEROLE",
					"ALTER ROLE classos_tenant BYPASSRLS",
					"CREATE ROLE ke_tan_cong LOGIN",
					"GRANT classos_migration TO classos_tenant",
					"GRANT ALL ON SCHEMA platform TO classos_tenant" }) {
				assertThatThrownBy(() -> statement.execute(sql)).as(sql).isInstanceOf(SQLException.class);
			}
		}
	}

	@Test
	@DisplayName("Role tenant không tạo được đối tượng, bảng tạm, extension, hàm; không đọc file, không chạy chương trình trên máy chủ DB")
	void shouldNotCreateObjectsOrTouchServerHost() throws SQLException {
		try (Connection connection = tenantConnection(); Statement statement = connection.createStatement()) {
			for (String sql : new String[] {
					"CREATE SCHEMA tuy_tien",
					"CREATE TEMP TABLE bang_tam (x int)",
					"CREATE EXTENSION IF NOT EXISTS dblink",
					"CREATE FUNCTION \"" + a.schema() + "\".f() RETURNS int LANGUAGE sql AS 'SELECT 1'",
					"CREATE FUNCTION public.f() RETURNS int LANGUAGE sql AS 'SELECT 1'",
					"CREATE TABLE public.bang_cong_khai (x int)",
					"COPY (SELECT 1) TO PROGRAM 'echo hi'",
					"COPY (SELECT 1) TO '/tmp/leak.txt'",
					"SELECT pg_read_file('/etc/passwd')",
					"SELECT pg_ls_dir('.')",
					"SELECT lo_import('/etc/passwd')" }) {
				assertThatThrownBy(() -> statement.execute(sql)).as(sql).isInstanceOf(SQLException.class);
			}
		}
	}

	@Test
	@DisplayName("Role tenant không đọc được dữ liệu platform, mật khẩu role, cấu hình máy chủ")
	void shouldNotReadPlatformDataOrServerSecrets() throws SQLException {
		try (Connection connection = tenantConnection(); Statement statement = connection.createStatement()) {
			for (String sql : new String[] {
					"SELECT * FROM platform.tenants",
					"SELECT * FROM platform.users",
					"SELECT * FROM platform.credentials",
					"SELECT * FROM platform.sessions",
					"SELECT * FROM platform.audit_events",
					"SELECT * FROM pg_authid",
					"SELECT * FROM pg_shadow",
					"SELECT * FROM pg_hba_file_rules",
					"SELECT * FROM pg_file_settings" }) {
				assertThatThrownBy(() -> statement.executeQuery(sql)).as(sql).isInstanceOf(SQLException.class);
			}
		}
	}

	@Test
	@DisplayName("Role tenant không sửa/xóa được audit hay lịch sử migration của tenant; không TRUNCATE bảng nghiệp vụ")
	void shouldNotTamperWithMigrationHistoryOrTruncate() throws SQLException {
		try (Connection connection = tenantConnection(); Statement statement = connection.createStatement()) {
			for (String schema : new String[] { a.schema(), b.schema() }) {
				assertThatThrownBy(() -> statement.execute("DELETE FROM \"" + schema + "\".flyway_schema_history")).isInstanceOf(SQLException.class);
				assertThatThrownBy(() -> statement.execute("TRUNCATE \"" + schema + "\".branches")).isInstanceOf(SQLException.class);
				assertThatThrownBy(() -> statement.execute("DROP TABLE \"" + schema + "\".branches")).isInstanceOf(SQLException.class);
			}
		}
	}

	@Test
	@DisplayName("Role tenant không thấy mật khẩu hay quyền của role khác qua catalog dành cho người dùng thường")
	void shouldNotExposeOtherRolesPasswords() throws SQLException {
		try (Connection connection = tenantConnection(); Statement statement = connection.createStatement()) {
			// pg_roles luôn đọc được nhưng không chứa mật khẩu (rolpassword luôn '********' / NULL).
			ResultSet roles = statement.executeQuery("SELECT rolname, rolsuper, rolcreaterole, rolcreatedb, rolbypassrls FROM pg_roles WHERE rolname = 'classos_tenant'");
			assertThat(roles.next()).isTrue();
			assertThat(roles.getBoolean("rolsuper")).isFalse();
			assertThat(roles.getBoolean("rolcreaterole")).isFalse();
			assertThat(roles.getBoolean("rolcreatedb")).isFalse();
			assertThat(roles.getBoolean("rolbypassrls")).isFalse();
		}
	}

	private static Connection tenantConnection() throws SQLException {
		return TestPostgres.connect(TestPostgres.TENANT_USER, TestPostgres.TENANT_PW);
	}

}
