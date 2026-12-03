package com.classos.platform.provisioning;

import static com.classos.support.ProvisioningTestSupport.schemaOf;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.classos.platform.identity.UserService;
import com.classos.platform.tenant.CreateTenantRequest;
import com.classos.platform.tenant.TenantRegistrationService;
import com.classos.support.AbstractIntegrationTest;
import com.classos.support.TestPostgres;

/** Quyền của các role runtime trên schema tenant vừa tạo (ADR-008, AGENTS.md §6.3). */
class TenantSchemaPrivilegesIT extends AbstractIntegrationTest {

	@Autowired
	private TenantProvisioningService service;

	@Autowired
	private TenantRegistrationService registration;

	@Autowired
	private UserService userService;

	private String schema;

	@BeforeEach
	void setUp() throws SQLException {
		TestPostgres.clearIdentity();
		TestPostgres.clearTenants();
		userService.createUser("chu@example.com", null, "Chủ", "mat-khau-123");
		UUID id = registration.create(new CreateTenantRequest("lop-quyen", "Lớp quyền", "chu@example.com")).id();
		service.processNext();
		schema = schemaOf(id);
	}

	@Test
	@DisplayName("Role tenant đọc, thêm, sửa, xóa được dữ liệu nghiệp vụ")
	void shouldLetTenantRoleUseBusinessTables() throws SQLException {
		try (Connection connection = TestPostgres.connect(TestPostgres.TENANT_USER, TestPostgres.TENANT_PW);
				Statement statement = connection.createStatement()) {
			assertThat(statement.executeQuery("SELECT count(*) FROM \"" + schema + "\".branches").next()).isTrue();
			statement.executeUpdate("INSERT INTO \"" + schema + "\".branches (name) VALUES ('Phụ')");
			statement.executeUpdate("UPDATE \"" + schema + "\".branches SET name = 'Phụ 2' WHERE name = 'Phụ'");
			assertThat(statement.executeUpdate("DELETE FROM \"" + schema + "\".branches WHERE name = 'Phụ 2'")).isEqualTo(1);
		}
	}

	@Test
	@DisplayName("Role tenant không có DDL: không tạo/xóa/xóa sạch bảng, không tạo đối tượng trong schema")
	void shouldDenyDdlToTenantRole() throws SQLException {
		try (Connection connection = TestPostgres.connect(TestPostgres.TENANT_USER, TestPostgres.TENANT_PW);
				Statement statement = connection.createStatement()) {
			for (String sql : new String[] {
					"CREATE TABLE \"" + schema + "\".moi (x int)",
					"DROP TABLE \"" + schema + "\".branches",
					"TRUNCATE \"" + schema + "\".branches",
					"ALTER TABLE \"" + schema + "\".branches ADD COLUMN y int",
					"CREATE SCHEMA tuy_tien" }) {
				assertThatThrownBy(() -> statement.execute(sql)).as(sql).isInstanceOf(SQLException.class);
			}
		}
	}

	@Test
	@DisplayName("Role tenant không đọc/sửa được lịch sử migration Flyway")
	void shouldDenyFlywayHistoryToTenantRole() throws SQLException {
		try (Connection connection = TestPostgres.connect(TestPostgres.TENANT_USER, TestPostgres.TENANT_PW);
				Statement statement = connection.createStatement()) {
			assertThatThrownBy(() -> statement.executeQuery("SELECT * FROM \"" + schema + "\".flyway_schema_history"))
					.hasMessageContaining("permission denied");
			assertThatThrownBy(() -> statement.executeUpdate("DELETE FROM \"" + schema + "\".flyway_schema_history"))
					.hasMessageContaining("permission denied");
		}
	}

	@Test
	@DisplayName("Bảng do migration tạo sau này trong schema cũng tự có quyền dữ liệu cho role tenant (quyền mặc định), trừ lịch sử Flyway")
	void shouldGrantDefaultPrivilegesOnFutureTables() throws SQLException {
		TestPostgres.execute("CREATE TABLE \"" + schema + "\".bang_sau (x int)");

		try (Connection connection = TestPostgres.connect(TestPostgres.TENANT_USER, TestPostgres.TENANT_PW);
				Statement statement = connection.createStatement()) {
			assertThat(statement.executeUpdate("INSERT INTO \"" + schema + "\".bang_sau VALUES (1)")).isEqualTo(1);
		}
	}

	@Test
	@DisplayName("Role tenant không thấy schema platform; role platform không thấy schema tenant")
	void shouldKeepRuntimeRolesApart() throws SQLException {
		try (Connection connection = TestPostgres.connect(TestPostgres.TENANT_USER, TestPostgres.TENANT_PW);
				Statement statement = connection.createStatement()) {
			assertThatThrownBy(() -> statement.executeQuery("SELECT * FROM platform.tenants"))
					.hasMessageContaining("permission denied");
		}
		try (Connection connection = TestPostgres.connect(TestPostgres.PLATFORM_USER, TestPostgres.PLATFORM_PW);
				Statement statement = connection.createStatement()) {
			assertThatThrownBy(() -> statement.executeQuery("SELECT * FROM \"" + schema + "\".branches"))
					.hasMessageContaining("permission denied");
		}
	}

}
