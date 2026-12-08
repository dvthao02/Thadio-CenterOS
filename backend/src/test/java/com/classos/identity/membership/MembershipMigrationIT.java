package com.classos.identity.membership;

import static com.classos.support.TestPostgres.MIGRATION_PW;
import static com.classos.support.TestPostgres.MIGRATION_USER;
import static com.classos.support.TestPostgres.PLATFORM_PW;
import static com.classos.support.TestPostgres.PLATFORM_USER;
import static com.classos.support.TestPostgres.TENANT_PW;
import static com.classos.support.TestPostgres.TENANT_USER;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.classos.support.RbacFixtures;
import com.classos.support.TestPostgres;

/** Ràng buộc và quyền của migration V003 trên PostgreSQL thật. */
class MembershipMigrationIT {

	private static final String INSUFFICIENT_PRIVILEGE = "42501";
	private static final String CHECK_VIOLATION = "23514";
	private static final String UNIQUE_VIOLATION = "23505";
	private static final String FK_VIOLATION = "23503";

	private UUID tenantId;
	private UUID userId;

	@BeforeEach
	void setUp() throws SQLException {
		TestPostgres.clearIdentity();
		TestPostgres.clearTenants();
		tenantId = RbacFixtures.createTenant("to-chuc-a", "ACTIVE");
		userId = UUID.randomUUID();
		TestPostgres.execute("INSERT INTO platform.users (id, email, display_name, status) VALUES (?, 'a@example.com', 'A', 'ACTIVE')", userId);
	}

	@Test
	@DisplayName("Một người chỉ có một membership trong một tổ chức; trạng thái phải hợp lệ")
	void shouldEnforceUniqueMembershipAndValidStatus() throws SQLException {
		TestPostgres.execute("INSERT INTO platform.memberships (tenant_id, user_id, status) VALUES (?, ?, 'ACTIVE')", tenantId, userId);

		assertSqlState(MIGRATION_USER, MIGRATION_PW,
				"INSERT INTO platform.memberships (tenant_id, user_id, status) VALUES ('" + tenantId + "', '" + userId + "', 'ACTIVE')",
				UNIQUE_VIOLATION);
		assertSqlState(MIGRATION_USER, MIGRATION_PW,
				"INSERT INTO platform.memberships (tenant_id, user_id, status) VALUES ('" + UUID.randomUUID() + "', '" + userId + "', 'ACTIVE')",
				FK_VIOLATION);
		UUID other = UUID.randomUUID();
		TestPostgres.execute("INSERT INTO platform.users (id, email, display_name, status) VALUES (?, 'b@example.com', 'B', 'ACTIVE')", other);
		assertSqlState(MIGRATION_USER, MIGRATION_PW,
				"INSERT INTO platform.memberships (tenant_id, user_id, status) VALUES ('" + tenantId + "', '" + other + "', 'BANNED')",
				CHECK_VIOLATION);
	}

	@Test
	@DisplayName("Không gán được role platform cho membership, và không gán role tenant cho quản trị platform")
	void shouldKeepPlatformAndTenantRolesSeparate() throws SQLException {
		UUID membershipId = UUID.randomUUID();
		TestPostgres.execute("INSERT INTO platform.memberships (id, tenant_id, user_id, status) VALUES (?, ?, ?, 'ACTIVE')",
				membershipId, tenantId, userId);

		assertSqlState(PLATFORM_USER, PLATFORM_PW,
				"INSERT INTO platform.membership_roles (membership_id, role_code) VALUES ('" + membershipId + "', 'PLATFORM_ADMIN')",
				FK_VIOLATION);
		assertSqlState(PLATFORM_USER, PLATFORM_PW,
				"INSERT INTO platform.membership_roles (membership_id, role_code, role_scope) VALUES ('" + membershipId + "', 'PLATFORM_ADMIN', 'PLATFORM')",
				CHECK_VIOLATION);
		assertSqlState(PLATFORM_USER, PLATFORM_PW,
				"INSERT INTO platform.membership_roles (membership_id, role_code) VALUES ('" + membershipId + "', 'KHONG_CO')",
				FK_VIOLATION);
		assertSqlState(PLATFORM_USER, PLATFORM_PW,
				"INSERT INTO platform.user_platform_roles (user_id, role_code) VALUES ('" + userId + "', 'OWNER')",
				FK_VIOLATION);
	}

	@Test
	@DisplayName("Role tenant không thể được gán permission platform (khóa ngoại kép)")
	void shouldRejectCrossScopeRolePermission() {
		assertSqlState(MIGRATION_USER, MIGRATION_PW,
				"INSERT INTO platform.role_permissions (role_code, permission_code, scope) VALUES ('TEACHER', 'platform.tenant.read', 'TENANT')",
				FK_VIOLATION);
		assertSqlState(MIGRATION_USER, MIGRATION_PW,
				"INSERT INTO platform.role_permissions (role_code, permission_code, scope) VALUES ('TEACHER', 'platform.tenant.read', 'PLATFORM')",
				FK_VIOLATION);
	}

	@Test
	@DisplayName("Role runtime đọc được danh mục quyền nhưng không sửa được roles, permissions, role_permissions")
	void shouldMakeRoleCatalogReadOnlyForRuntime() {
		assertSqlState(PLATFORM_USER, PLATFORM_PW, "INSERT INTO platform.roles (code, scope, data_scope) VALUES ('X', 'TENANT', 'ORGANIZATION')", INSUFFICIENT_PRIVILEGE);
		assertSqlState(PLATFORM_USER, PLATFORM_PW, "UPDATE platform.roles SET data_scope = 'ORGANIZATION'", INSUFFICIENT_PRIVILEGE);
		assertSqlState(PLATFORM_USER, PLATFORM_PW, "DELETE FROM platform.permissions", INSUFFICIENT_PRIVILEGE);
		assertSqlState(PLATFORM_USER, PLATFORM_PW,
				"INSERT INTO platform.role_permissions (role_code, permission_code, scope) VALUES ('TEACHER', 'tuition.finalize', 'TENANT')",
				INSUFFICIENT_PRIVILEGE);
		assertSqlState(PLATFORM_USER, PLATFORM_PW, "DELETE FROM platform.role_permissions", INSUFFICIENT_PRIVILEGE);
	}

	@Test
	@DisplayName("Role runtime thêm được membership và role, đổi được trạng thái, nhưng không xóa membership hay đổi tenant/user")
	void shouldGrantMinimalMembershipPrivilegesToRuntime() throws SQLException {
		UUID membershipId = UUID.randomUUID();
		try (Connection connection = TestPostgres.connect(PLATFORM_USER, PLATFORM_PW);
				Statement statement = connection.createStatement()) {
			statement.executeUpdate("INSERT INTO platform.memberships (id, tenant_id, user_id, status) VALUES ('" + membershipId
					+ "', '" + tenantId + "', '" + userId + "', 'ACTIVE')");
			statement.executeUpdate("INSERT INTO platform.membership_roles (membership_id, role_code) VALUES ('" + membershipId + "', 'TEACHER')");
			statement.executeUpdate("UPDATE platform.memberships SET status = 'REVOKED', version = version + 1 WHERE id = '" + membershipId + "'");
			statement.executeUpdate("DELETE FROM platform.membership_roles WHERE membership_id = '" + membershipId + "'");
		}

		assertSqlState(PLATFORM_USER, PLATFORM_PW, "DELETE FROM platform.memberships", INSUFFICIENT_PRIVILEGE);
		assertSqlState(PLATFORM_USER, PLATFORM_PW, "UPDATE platform.memberships SET user_id = gen_random_uuid()", INSUFFICIENT_PRIVILEGE);
		assertSqlState(PLATFORM_USER, PLATFORM_PW, "UPDATE platform.memberships SET tenant_id = gen_random_uuid()", INSUFFICIENT_PRIVILEGE);
	}

	@Test
	@DisplayName("Role tenant không đọc được membership, role hay permission")
	void shouldDenyTenantRoleAccessToAccessTables() {
		for (String table : new String[] { "memberships", "membership_roles", "roles", "permissions", "role_permissions", "user_platform_roles",
				"tenant_roles", "tenant_role_permissions", "tenant_role_changes", "membership_tenant_roles", "membership_grants",
				"staff_roles", "staff_role_permissions", "user_staff_roles", "user_platform_grants" }) {
			assertSqlState(TENANT_USER, TENANT_PW, "SELECT * FROM platform." + table, INSUFFICIENT_PRIVILEGE);
		}
	}

	private static void assertSqlState(String user, String password, String sql, String expectedSqlState) {
		assertThatThrownBy(() -> {
			try (Connection connection = TestPostgres.connect(user, password);
					Statement statement = connection.createStatement()) {
				statement.execute(sql);
			}
		}).isInstanceOfSatisfying(SQLException.class, e -> assertThat(e.getSQLState()).isEqualTo(expectedSqlState));
	}

}
