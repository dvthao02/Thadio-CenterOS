package com.classos.identity.membership;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.classos.identity.access.Permission;
import com.classos.support.TestPostgres;

/**
 * KHÓA ma trận quyền đã duyệt (ADR-014). Mọi thay đổi quyền phải sửa cả migration lẫn test này,
 * nên không thể đổi quyền "âm thầm". Ma trận dưới đây viết tay, không sinh từ code, để không thành vòng lặp tự chứng minh.
 */
class RbacMatrixIT {

	private static final Set<String> MANAGER = Set.of(
			"branch.read", "branch.manage", "teacher.read", "teacher.manage",
			"student.read", "student.create", "student.update", "guardian.read", "guardian.manage",
			"class.read", "class.manage", "enrollment.manage", "schedule.manage",
			"attendance.read", "attendance.write", "attendance.adjust",
			"tuition.read", "payment.read", "report.read");

	private static final Set<String> OWNER = union(MANAGER,
			"membership.manage", "tuition.manage", "tuition.finalize", "payment.record", "settings.manage", "data.export");

	private static final Map<String, Set<String>> EXPECTED = Map.of(
			"OWNER", OWNER,
			"MANAGER", MANAGER,
			"TEACHER", Set.of("branch.read", "student.read", "class.read", "attendance.read", "attendance.write"),
			"ACCOUNTANT", Set.of("branch.read", "student.read", "class.read",
					"tuition.read", "tuition.manage", "tuition.finalize", "payment.read", "payment.record", "report.read"),
			"GUARDIAN", Set.of("parent.read"),
			"PLATFORM_ADMIN", Set.of("platform.tenant.read", "platform.tenant.manage", "platform.subscription.manage", "platform.owner.manage",
					"platform.billing.read", "platform.billing.record", "platform.billing.void", "platform.settings.manage",
					"platform.user.read", "platform.user.manage", "platform.user.recover", "platform.support.read", "platform.support.manage",
					"platform.announcement.manage", "platform.system.read", "platform.audit.read", "platform.diagnostics.read",
					"platform.diagnostics.manage", "platform.backup.read", "platform.backup.manage", "platform.access.manage"));

	private static final Map<String, String> EXPECTED_DATA_SCOPE = Map.of(
			"OWNER", "ORGANIZATION",
			"MANAGER", "ORGANIZATION",
			"TEACHER", "ASSIGNED_CLASSES",
			"ACCOUNTANT", "ORGANIZATION",
			"GUARDIAN", "LINKED_CHILDREN",
			"PLATFORM_ADMIN", "NONE");

	@Test
	@DisplayName("Ma trận role → permission trong DB đúng từng dòng với bảng đã duyệt")
	void shouldMatchApprovedRolePermissionMatrix() throws SQLException {
		Map<String, Set<String>> actual = new HashMap<>();
		try (Connection connection = TestPostgres.connect(TestPostgres.PLATFORM_USER, TestPostgres.PLATFORM_PW);
				Statement statement = connection.createStatement();
				ResultSet rows = statement.executeQuery("SELECT role_code, permission_code FROM platform.role_permissions")) {
			while (rows.next()) {
				actual.computeIfAbsent(rows.getString(1), key -> new HashSet<>()).add(rows.getString(2));
			}
		}

		assertThat(actual).isEqualTo(EXPECTED);
	}

	@Test
	@DisplayName("Danh sách role và phạm vi dữ liệu của từng role đúng như đã duyệt")
	void shouldMatchApprovedRolesAndDataScopes() throws SQLException {
		Map<String, String> actual = new HashMap<>();
		try (Connection connection = TestPostgres.connect(TestPostgres.PLATFORM_USER, TestPostgres.PLATFORM_PW);
				Statement statement = connection.createStatement();
				ResultSet rows = statement.executeQuery("SELECT code, data_scope FROM platform.roles")) {
			while (rows.next()) {
				actual.put(rows.getString(1), rows.getString(2));
			}
		}

		assertThat(actual).isEqualTo(EXPECTED_DATA_SCOPE);
	}

	@Test
	@DisplayName("Enum Permission trong code và bảng permissions trong DB khớp nhau hai chiều, đúng scope")
	void shouldKeepPermissionEnumAndDatabaseInSync() throws SQLException {
		Map<String, String> db = new HashMap<>();
		try (Connection connection = TestPostgres.connect(TestPostgres.PLATFORM_USER, TestPostgres.PLATFORM_PW);
				Statement statement = connection.createStatement();
				ResultSet rows = statement.executeQuery("SELECT code, scope FROM platform.permissions")) {
			while (rows.next()) {
				db.put(rows.getString(1), rows.getString(2));
			}
		}

		Map<String, String> code = Arrays.stream(Permission.values())
				.collect(Collectors.toMap(Permission::code, p -> p.isPlatform() ? "PLATFORM" : "TENANT"));
		assertThat(db).isEqualTo(code);
	}

	@Test
	@DisplayName("Không role tenant nào có permission platform và ngược lại; PLATFORM_ADMIN không đọc được dữ liệu học viên (SEC-006)")
	void shouldKeepPlatformAndTenantPermissionsSeparate() throws SQLException {
		try (Connection connection = TestPostgres.connect(TestPostgres.PLATFORM_USER, TestPostgres.PLATFORM_PW);
				Statement statement = connection.createStatement();
				ResultSet rows = statement.executeQuery("""
						SELECT count(*)
						FROM platform.role_permissions rp
						JOIN platform.roles r ON r.code = rp.role_code
						JOIN platform.permissions p ON p.code = rp.permission_code
						WHERE r.scope <> p.scope
						   OR (r.scope = 'TENANT' AND rp.permission_code LIKE 'platform.%')
						   OR (r.code = 'PLATFORM_ADMIN' AND rp.permission_code NOT LIKE 'platform.%')""")) {
			rows.next();
			assertThat(rows.getInt(1)).isZero();
		}
	}

	private static Set<String> union(Set<String> base, String... more) {
		Set<String> result = new HashSet<>(base);
		result.addAll(Arrays.asList(more));
		return Set.copyOf(result);
	}

}
