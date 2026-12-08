package com.classos.platform;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;

import com.classos.identity.account.UserService;
import com.classos.support.AbstractTenantIT;
import com.classos.support.RbacFixtures;
import com.classos.support.TestHttpClient;
import com.classos.support.TestHttpClient.Response;
import com.classos.support.TestPostgres;

/** ADR-028: hai bảng phân quyền tách biệt (nhân viên ClassOS và nhân sự trung tâm). */
class PermissionTablesIT extends AbstractTenantIT {

	private static final String PASSWORD = "mat-khau-dung-123";
	private static final String CONFIRM = "\"confirmation\":{\"password\":\"" + PASSWORD + "\"}";
	private static final String ACCESS = "/api/v1/platform/access";

	@Value("${local.server.port}")
	private int port;

	@Autowired
	private UserService userService;

	private ProvisionedTenant a;
	private ProvisionedTenant b;
	private TestHttpClient admin;
	private TestHttpClient ownerA;
	private UUID adminId;

	@BeforeEach
	void setUp() throws Exception {
		TestPostgres.clearIdentity();
		TestPostgres.clearTenants();
		adminId = userService.createUser("admin@example.com", null, "Quản trị", PASSWORD).getId();
		RbacFixtures.grantPlatformAdmin(adminId);
		a = provisionTenant("to-chuc-a", "chu.a@example.com");
		b = provisionTenant("to-chuc-b", "chu.b@example.com");
		admin = loggedIn("admin@example.com");
		ownerA = loggedIn("chu.a@example.com");
	}

	// ---------- Bảng 1: nhân viên ClassOS ----------

	@Test
	@DisplayName("Vai nhân viên: phải nhập đúng mật khẩu; tích quyền thao tác thì có kèm quyền xem; không nhận quyền phân quyền")
	void shouldBuildStaffRole() throws Exception {
		assertThat(admin.post(ACCESS + "/roles", "{\"name\":\"Chăm sóc\",\"confirmation\":{\"password\":\"sai-mat-khau\"}}").status()).isEqualTo(400);
		Response created = admin.post(ACCESS + "/roles", "{\"name\":\"Chăm sóc\"," + CONFIRM + "}");
		assertThat(created.status()).isEqualTo(200);
		assertThat(created.<List<String>>json("$.roles[0].permissions")).containsExactly("platform.tenant.read");
		assertThat(created.<List<String>>json("$.items[*].code")).contains("platform.billing.void").doesNotContain("platform.access.manage");
		String roleId = created.json("$.roles[0].id");
		assertThat(admin.post(ACCESS + "/roles", "{\"name\":\"chăm SÓC\"," + CONFIRM + "}").status()).isEqualTo(409);

		assertThat(saveStaffRole(roleId, 0, "platform.access.manage").status()).isEqualTo(400);
		assertThat(saveStaffRole(roleId, 0, "student.read").status()).isEqualTo(400);
		Response saved = saveStaffRole(roleId, 0, "platform.support.manage");
		assertThat(saved.status()).isEqualTo(200);
		assertThat(saved.<List<String>>json("$.roles[0].permissions"))
				.containsExactly("platform.support.manage", "platform.support.read", "platform.tenant.read");
		assertThat(saveStaffRole(roleId, 0, "platform.support.read").status()).as("phiên bản cũ").isEqualTo(409);
		assertThat(count("SELECT count(*) FROM platform.audit_events WHERE action IN ('staff_role.created', 'staff_role.updated')")).isEqualTo(2);

		assertThatThrownBy(() -> runtime("INSERT INTO platform.staff_role_permissions (staff_role_id, permission_code) VALUES ('" + roleId
				+ "', 'platform.access.manage')")).isInstanceOf(SQLException.class);
	}

	@Test
	@DisplayName("Nhân viên chỉ có đúng quyền được tích, không phân quyền hay đụng vào quản trị; gỡ vai thì mất quyền ngay")
	void shouldLimitStaffToTickedPermissions() throws Exception {
		String roleId = admin.post(ACCESS + "/roles", "{\"name\":\"Hỗ trợ\"," + CONFIRM + "}").json("$.roles[0].id");
		assertThat(saveStaffRole(roleId, 0, "platform.support.manage\",\"platform.user.manage").status()).isEqualTo(200);

		String body = "{\"identifier\":\"nv@example.com\",\"displayName\":\"Nhân viên\",\"roleIds\":[\"" + roleId + "\"]," + CONFIRM + "}";
		Response added = admin.post(ACCESS + "/staff", body);
		assertThat(added.status()).isEqualTo(201);
		assertThat(added.<String>json("$.passwordLink.token")).isNotBlank();
		assertThat(added.headers().firstValue("cache-control")).hasValueSatisfying(value -> assertThat(value).contains("no-store"));
		assertThat(admin.post(ACCESS + "/staff", body).status()).isEqualTo(409);
		UUID staffId = userId("nv@example.com");
		// Cho nhân viên mới cùng mật khẩu với quản trị để đăng nhập trong test (ngoài thực tế họ tự đặt bằng link).
		TestPostgres.execute("UPDATE platform.credentials SET password_hash = (SELECT password_hash FROM platform.credentials WHERE user_id = ?) WHERE user_id = ?",
				adminId, staffId);
		TestHttpClient staff = loggedIn("nv@example.com");

		assertThat(staff.get("/api/v1/auth/platform-access").<List<String>>json("$.permissions")).containsExactly("platform.support.manage",
				"platform.support.read", "platform.tenant.read", "platform.user.manage", "platform.user.read");
		assertThat(staff.get("/api/v1/platform/support-cases").status()).isEqualTo(200);
		assertThat(staff.get("/api/v1/platform/payments").status()).isEqualTo(403);
		assertThat(staff.get(ACCESS).status()).isEqualTo(403);
		assertThat(staff.post("/api/v1/platform/admins", "{\"identifier\":\"x@example.com\",\"displayName\":\"x\"," + CONFIRM + "}").status())
				.isEqualTo(403);
		String reason = "{\"reason\":\"OTHER\"}";
		assertThat(staff.post("/api/v1/platform/users/" + adminId + "/disable", reason).status()).isEqualTo(409);
		assertThat(staff.post("/api/v1/platform/users/" + adminId + "/revoke-sessions", reason).status()).isEqualTo(409);
		assertThat(admin.post("/api/v1/platform/users/" + staffId + "/password-link", "").status()).isEqualTo(409);

		assertThat(admin.post(ACCESS + "/roles/" + roleId + "/delete", "{" + CONFIRM + "}").status()).as("đang có người dùng").isEqualTo(409);
		Response removed = admin.put(ACCESS + "/staff/" + staffId, "{\"roleIds\":[]," + CONFIRM + "}");
		assertThat(removed.status()).isEqualTo(200);
		assertThat(removed.<List<String>>json("$.staff[*].email")).containsExactly("admin@example.com");
		assertThat(staff.get("/api/v1/platform/support-cases").status()).isEqualTo(401);
		assertThat(admin.post(ACCESS + "/roles/" + roleId + "/delete", "{" + CONFIRM + "}").status()).isEqualTo(200);
	}

	@Test
	@DisplayName("Không gán vai ClassOS cho tài khoản đang thuộc trung tâm hay cho người đã toàn quyền (kể cả chính mình)")
	void shouldKeepStaffAccountsSeparate() throws Exception {
		String roleId = admin.post(ACCESS + "/roles", "{\"name\":\"Hỗ trợ\"," + CONFIRM + "}").json("$.roles[0].id");
		String roles = "\"roleIds\":[\"" + roleId + "\"]," + CONFIRM + "}";
		assertThat(admin.post(ACCESS + "/staff", "{\"identifier\":\"chu.a@example.com\"," + roles).status()).isEqualTo(409);
		assertThat(admin.post(ACCESS + "/staff", "{\"identifier\":\"admin@example.com\"," + roles).status()).isEqualTo(409);
		assertThat(admin.put(ACCESS + "/staff/" + adminId, "{\"roleIds\":[]," + CONFIRM + "}").status()).isEqualTo(409);
		assertThat(ownerA.get(ACCESS).status()).isEqualTo(403);
	}

	// ---------- Bảng 2: trung tâm ----------

	@Test
	@DisplayName("Chủ tích thêm xem phụ huynh cho Kế toán: có hiệu lực ngay, chỉ ở trung tâm đó, và chỉ chủ xem được bảng")
	void shouldChangeSystemRolePerCenter() throws Exception {
		TestHttpClient accountantA = member(a, ownerA, "kt.a@example.com", "ACCOUNTANT");
		TestHttpClient accountantB = member(b, loggedIn("chu.b@example.com"), "kt.b@example.com", "ACCOUNTANT");
		assertThat(accountantA.get(base(a) + "/guardians").status()).isEqualTo(403);
		assertThat(accountantA.get(base(a) + "/roles").status()).isEqualTo(403);
		assertThat(ownerA.get(base(b) + "/roles").status()).isEqualTo(404);

		Response table = ownerA.get(base(a) + "/roles");
		assertThat(table.<List<String>>json("$.roles[*].key")).containsExactly("OWNER", "MANAGER", "TEACHER", "ACCOUNTANT");
		assertThat(table.<List<Boolean>>json("$.roles[*].isLocked")).containsExactly(true, false, false, false);
		List<String> defaults = table.json("$.roles[3].defaultPermissions");

		Response changed = ownerA.put(base(a) + "/roles/system/ACCOUNTANT", permissions(defaults, 0, "guardian.read"));
		assertThat(changed.status()).isEqualTo(200);
		assertThat(changed.<List<String>>json("$.roles[3].permissions")).contains("guardian.read").doesNotContain("guardian.manage");
		assertThat(accountantA.get(base(a) + "/guardians").status()).isEqualTo(200);
		assertThat(accountantA.post(base(a) + "/guardians", "{\"fullName\":\"Phụ huynh\",\"phone\":\"0901234567\"}").status()).isEqualTo(403);
		assertThat(accountantB.get(base(b) + "/guardians").status()).isEqualTo(403);
		assertThat(ownerA.put(base(a) + "/roles/system/ACCOUNTANT", permissions(defaults, 0)).status()).as("phiên bản cũ").isEqualTo(409);

		Response restored = ownerA.put(base(a) + "/roles/system/ACCOUNTANT", permissions(defaults, 1));
		assertThat(restored.status()).isEqualTo(200);
		assertThat(accountantA.get(base(a) + "/guardians").status()).isEqualTo(403);
		assertThat(count("SELECT count(*) FROM platform.tenant_role_changes")).isZero();
		assertThat(count("SELECT count(*) FROM platform.audit_events WHERE action = 'tenant_role.permissions_changed'")).isEqualTo(2);
	}

	@Test
	@DisplayName("Bỏ tích thì mất quyền; quyền bị khóa, quyền tiền cho Giáo viên và vai Chủ đều bị từ chối")
	void shouldEnforceCenterLimits() throws Exception {
		TestHttpClient manager = member(a, ownerA, "ql@example.com", "MANAGER");
		assertThat(manager.get(base(a) + "/teachers").status()).isEqualTo(200);
		assertThat(ownerA.put(base(a) + "/roles/system/MANAGER", "{\"permissions\":[\"student.read\"],\"version\":0}").status()).isEqualTo(200);
		assertThat(manager.get(base(a) + "/teachers").status()).isEqualTo(403);
		assertThat(manager.get(base(a) + "/students").status()).isEqualTo(200);
		assertThat(manager.get(base(a) + "/branches").status()).as("quyền nền").isEqualTo(200);

		for (String locked : List.of("membership.manage", "settings.manage", "data.export", "parent.read", "platform.tenant.read")) {
			assertThat(ownerA.put(base(a) + "/roles/system/ACCOUNTANT", "{\"permissions\":[\"" + locked + "\"],\"version\":0}").status())
					.as(locked).isEqualTo(400);
		}
		for (String refused : List.of("tuition.read", "payment.record", "report.read", "teacher.read", "class.manage", "guardian.read")) {
			assertThat(ownerA.put(base(a) + "/roles/system/TEACHER", "{\"permissions\":[\"" + refused + "\"],\"version\":0}").status())
					.as(refused).isEqualTo(400);
		}
		assertThat(ownerA.put(base(a) + "/roles/system/OWNER", "{\"permissions\":[],\"version\":0}").status()).isEqualTo(400);
		assertThat(ownerA.put(base(a) + "/roles/system/GUARDIAN", "{\"permissions\":[],\"version\":0}").status()).isEqualTo(400);
		assertThatThrownBy(() -> runtime("INSERT INTO platform.tenant_role_changes (tenant_id, role_code, permission_code, is_granted) VALUES ('"
				+ a.id() + "', 'TEACHER', 'tuition.read', true)")).isInstanceOf(SQLException.class);
	}

	@Test
	@DisplayName("Vai tự thêm: gán cho nhân sự, hiện trong tổ chức của họ, không dùng được ở trung tâm khác, đang dùng thì không xóa")
	void shouldManageCustomRole() throws Exception {
		String roleId = createRole(a, "Lễ tân", "ORGANIZATION");
		assertThat(ownerA.post(base(a) + "/roles", "{\"name\":\"lễ TÂN\",\"dataScope\":\"ORGANIZATION\"}").status()).isEqualTo(409);
		assertThat(ownerA.put(base(a) + "/roles/" + roleId, "{\"name\":\"Lễ tân\",\"permissions\":[\"student.create\"],\"version\":0}").status())
				.isEqualTo(200);

		userService.createUser("lt@example.com", null, "Lễ tân", PASSWORD);
		Response added = ownerA.post(base(a) + "/members", "{\"identifier\":\"lt@example.com\",\"customRoleIds\":[\"" + roleId + "\"]}");
		assertThat(added.status()).isEqualTo(201);
		assertThat(added.<List<String>>json("$.roles")).isEmpty();
		assertThat(added.<List<String>>json("$.customRoles[*].name")).containsExactly("Lễ tân");

		TestHttpClient reception = loggedIn("lt@example.com");
		Response mine = reception.get("/api/v1/auth/memberships");
		assertThat(mine.<List<String>>json("$[0].customRoles")).containsExactly("Lễ tân");
		assertThat(mine.<List<String>>json("$[0].permissions")).containsExactly("branch.read", "student.create", "student.read");
		assertThat(reception.post(base(a) + "/students", "{\"fullName\":\"Học viên mới\"}").status()).isEqualTo(201);
		assertThat(reception.get(base(a) + "/invoices").status()).isEqualTo(403);

		TestHttpClient ownerB = loggedIn("chu.b@example.com");
		userService.createUser("khac@example.com", null, "Khác", PASSWORD);
		assertThat(ownerB.post(base(b) + "/members", "{\"identifier\":\"khac@example.com\",\"customRoleIds\":[\"" + roleId + "\"]}").status())
				.isEqualTo(400);
		assertThat(ownerB.post(base(b) + "/roles/" + roleId + "/delete", "{}").status()).isEqualTo(404);
		assertThat(ownerB.put(base(b) + "/roles/" + roleId, "{\"name\":\"x\",\"permissions\":[],\"version\":1}").status()).isEqualTo(404);
		UUID membershipB = (UUID) TestPostgres.scalar("SELECT id FROM platform.memberships WHERE tenant_id = ?", b.id());
		assertThatThrownBy(() -> runtime("INSERT INTO platform.membership_tenant_roles (membership_id, tenant_id, tenant_role_id) VALUES ('"
				+ membershipB + "', '" + b.id() + "', '" + roleId + "')")).isInstanceOf(SQLException.class);

		assertThat(ownerA.post(base(a) + "/roles/" + roleId + "/delete", "{}").status()).isEqualTo(409);
		String userId = added.json("$.userId");
		assertThat(ownerA.post(base(a) + "/members/" + userId + "/revoke", "{}").status()).isEqualTo(200);
		assertThat(reception.get(base(a) + "/students").status()).isEqualTo(404);
		assertThat(ownerA.post(base(a) + "/roles/" + roleId + "/delete", "{}").status()).isEqualTo(200);
	}

	@Test
	@DisplayName("Vai tự thêm phạm vi lớp được giao chỉ thấy lớp mình dạy")
	void shouldScopeAssignedClassRole() throws Exception {
		String roleId = createRole(a, "Trợ giảng", "ASSIGNED_CLASSES");
		assertThat(ownerA.put(base(a) + "/roles/" + roleId, "{\"name\":\"Trợ giảng\",\"permissions\":[\"payment.read\"],\"version\":0}").status())
				.isEqualTo(400);
		assertThat(ownerA.put(base(a) + "/roles/" + roleId, "{\"name\":\"Trợ giảng\",\"permissions\":[\"attendance.write\"],\"version\":0}").status())
				.isEqualTo(200);
		String teacherId = ownerA.post(base(a) + "/teachers", "{\"fullName\":\"Trợ giảng An\"}").json("$.id");
		userService.createUser("tg@example.com", null, "An", PASSWORD);
		assertThat(ownerA.post(base(a) + "/members", "{\"identifier\":\"tg@example.com\",\"customRoleIds\":[\"" + roleId + "\"],\"teacherId\":\""
				+ teacherId + "\"}").status()).isEqualTo(201);
		String mine = ownerA.post(base(a) + "/classes", "{\"name\":\"Lớp của An\"}").json("$.id");
		String other = ownerA.post(base(a) + "/classes", "{\"name\":\"Lớp khác\"}").json("$.id");
		assertThat(ownerA.put(base(a) + "/classes/" + mine + "/teachers/" + teacherId, "{}").status()).isEqualTo(200);

		TestHttpClient assistant = loggedIn("tg@example.com");
		assertThat(assistant.get(base(a) + "/classes").<List<String>>json("$.items[*].id")).containsExactly(mine);
		assertThat(assistant.get(base(a) + "/classes/" + other).status()).isEqualTo(404);
	}

	private Response saveStaffRole(String roleId, long version, String permission) throws Exception {
		return admin.put(ACCESS + "/roles", "{\"roles\":[{\"id\":\"" + roleId + "\",\"name\":\"Hỗ trợ\",\"permissions\":[\"" + permission
				+ "\"],\"version\":" + version + "}]," + CONFIRM + "}");
	}

	private String createRole(ProvisionedTenant tenant, String name, String scope) throws Exception {
		Response created = ownerA.post(base(tenant) + "/roles", "{\"name\":\"" + name + "\",\"dataScope\":\"" + scope + "\"}");
		assertThat(created.status()).isEqualTo(200);
		return created.<List<String>>json("$.roles[?(@.isSystem == false)].key").getFirst();
	}

	private static String permissions(List<String> base, long version, String... more) {
		List<String> all = new java.util.ArrayList<>(base);
		all.addAll(List.of(more));
		return "{\"permissions\":[\"" + String.join("\",\"", all) + "\"],\"version\":" + version + "}";
	}

	private TestHttpClient member(ProvisionedTenant tenant, TestHttpClient owner, String email, String role) throws Exception {
		userService.createUser(email, null, role, PASSWORD);
		assertThat(owner.post(base(tenant) + "/members", "{\"identifier\":\"" + email + "\",\"roles\":[\"" + role + "\"]}").status()).isEqualTo(201);
		return loggedIn(email);
	}

	private static String base(ProvisionedTenant tenant) {
		return "/api/v1/tenants/" + tenant.id();
	}

	private static UUID userId(String email) throws Exception {
		return (UUID) TestPostgres.scalar("SELECT id FROM platform.users WHERE email = ?", email);
	}

	private static long count(String sql) throws Exception {
		return ((Number) TestPostgres.scalar(sql)).longValue();
	}

	/** Chạy bằng đúng role database của ứng dụng: ràng buộc phải giữ được cả khi mã Java sai. */
	private static void runtime(String sql) throws SQLException {
		try (Connection connection = TestPostgres.connect(TestPostgres.PLATFORM_USER, TestPostgres.PLATFORM_PW);
				Statement statement = connection.createStatement()) {
			statement.executeUpdate(sql);
		}
	}

	private TestHttpClient loggedIn(String email) throws Exception {
		TestHttpClient client = new TestHttpClient(port);
		client.get("/api/v1/auth/csrf");
		assertThat(client.post("/api/v1/auth/login", "{\"identifier\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}").status())
				.isEqualTo(200);
		return client;
	}

}
