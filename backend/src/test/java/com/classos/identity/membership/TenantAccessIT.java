package com.classos.identity.membership;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.SQLException;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;

import com.classos.identity.account.UserService;
import com.classos.support.AbstractIntegrationTest;
import com.classos.support.RbacFixtures;
import com.classos.support.TestHttpClient;
import com.classos.support.TestHttpClient.Response;
import com.classos.support.TestPostgres;

/**
 * Kiểm quyền qua HTTP thật với controller thăm dò (chỉ có trong test): SEC-002, SEC-004 (fail closed), SEC-006.
 */
class TenantAccessIT extends AbstractIntegrationTest {

	private static final String PASSWORD = "mat-khau-dung-123";

	@Value("${local.server.port}")
	private int port;

	@Autowired
	private UserService userService;

	@Autowired
	private MembershipService membershipService;

	private UUID tenantA;
	private UUID tenantB;
	private UUID teacher;
	private UUID accountant;
	private UUID owner;
	private UUID outsider;

	@BeforeEach
	void setUp() throws SQLException {
		TestPostgres.clearIdentity();
		TestPostgres.clearTenants();
		tenantA = RbacFixtures.createTenant("to-chuc-a", "ACTIVE");
		tenantB = RbacFixtures.createTenant("to-chuc-b", "ACTIVE");
		teacher = newUser("teacher@example.com");
		accountant = newUser("accountant@example.com");
		owner = newUser("owner@example.com");
		outsider = newUser("outsider@example.com");
		membershipService.grant(tenantA, teacher, Set.of(TenantRole.TEACHER));
		membershipService.grant(tenantA, accountant, Set.of(TenantRole.ACCOUNTANT));
		membershipService.grant(tenantA, owner, Set.of(TenantRole.OWNER));
	}

	// ---------- Có/không có quyền ----------

	@Test
	@DisplayName("Thành viên có permission thì vào được; context có đúng role và phạm vi dữ liệu")
	void shouldAllowMemberWithPermission() throws Exception {
		TestHttpClient client = loggedIn("teacher@example.com");

		Response response = client.get(studentsPath(tenantA));

		assertThat(response.status()).isEqualTo(200);
		assertThat(response.<List<String>>json("$.roles")).containsExactly("TEACHER");
		assertThat(response.<List<String>>json("$.dataScopes")).containsExactly("ASSIGNED_CLASSES");
		assertThat(response.<String>json("$.tenantId")).isEqualTo(tenantA.toString());
	}

	@Test
	@DisplayName("Thành viên thiếu permission bị 403 ACCESS_DENIED; role có permission thì được")
	void shouldDenyMemberWithoutPermission() throws Exception {
		Response teacherTry = loggedIn("teacher@example.com").post(paymentsPath(tenantA), "{}");
		Response accountantTry = loggedIn("accountant@example.com").post(paymentsPath(tenantA), "{}");

		assertThat(teacherTry.status()).isEqualTo(403);
		assertThat(teacherTry.<String>json("$.code")).isEqualTo("ACCESS_DENIED");
		assertThat(accountantTry.status()).isEqualTo(200);
	}

	@Test
	@DisplayName("GUARDIAN chỉ có cổng phụ huynh: không vào được chức năng nhân viên")
	void shouldLimitGuardianToParentPortal() throws Exception {
		UUID guardian = newUser("guardian@example.com");
		membershipService.grant(tenantA, guardian, Set.of(TenantRole.GUARDIAN));
		TestHttpClient client = loggedIn("guardian@example.com");

		assertThat(client.get(parentPath(tenantA)).status()).isEqualTo(200);
		assertThat(client.get(studentsPath(tenantA)).status()).isEqualTo(403);
	}

	@Test
	@DisplayName("Một người mang hai role (gia sư: OWNER + TEACHER) được hợp quyền; phạm vi dữ liệu chỉ lấy từ các role cấp quyền đang dùng (ADR-022)")
	void shouldUnionPermissionsAndScopeByRequiredPermission() throws Exception {
		UUID tutor = newUser("tutor@example.com");
		membershipService.grant(tenantA, tutor, Set.of(TenantRole.OWNER, TenantRole.TEACHER));
		TestHttpClient client = loggedIn("tutor@example.com");

		Response response = client.post(paymentsPath(tenantA), "{}");

		assertThat(response.status()).isEqualTo(200);
		assertThat(response.<List<String>>json("$.roles")).containsExactly("OWNER", "TEACHER");
		// Ghi thu chỉ do OWNER cấp; xem học viên do cả hai role cấp.
		assertThat(response.<List<String>>json("$.dataScopes")).containsExactly("ORGANIZATION");
		assertThat(client.get(studentsPath(tenantA)).<List<String>>json("$.dataScopes")).containsExactly("ASSIGNED_CLASSES", "ORGANIZATION");
	}

	// ---------- Cách ly giữa các tổ chức (SEC-002) ----------

	@Test
	@DisplayName("SEC-002: người ngoài tổ chức và tổ chức không tồn tại cho cùng một phản hồi 404 (không dò được tổ chức có thật)")
	void shouldReturnIdenticalNotFoundForNonMemberAndUnknownTenant() throws Exception {
		TestHttpClient client = loggedIn("outsider@example.com");

		Response nonMember = client.get(studentsPath(tenantA));
		Response unknown = client.get(studentsPath(UUID.randomUUID()));

		for (Response response : new Response[] { nonMember, unknown }) {
			assertThat(response.status()).isEqualTo(404);
			assertThat(response.<String>json("$.code")).isEqualTo("TENANT_NOT_FOUND");
			assertThat(response.<String>json("$.detail")).isEqualTo(nonMember.<String>json("$.detail"));
		}
	}

	@Test
	@DisplayName("SEC-002: thành viên tổ chức A không vào được tổ chức B dù biết id")
	void shouldNotLetMemberOfTenantAEnterTenantB() throws Exception {
		TestHttpClient client = loggedIn("teacher@example.com");

		assertThat(client.get(studentsPath(tenantA)).status()).isEqualTo(200);
		assertThat(client.get(studentsPath(tenantB)).status()).isEqualTo(404);
	}

	@Test
	@DisplayName("Giả mạo header X-Tenant-Id, X-Role hoặc tenantId trong query không có tác dụng")
	void shouldIgnoreClientSuppliedTenantAndRole() throws Exception {
		TestHttpClient client = loggedIn("teacher@example.com");

		Response spoofedRole = client.getWithHeaders(studentsPath(tenantB), "X-Tenant-Id", tenantA.toString(), "X-Role", "OWNER");
		Response spoofedQuery = client.get(studentsPath(tenantB) + "?tenantId=" + tenantA + "&role=OWNER");

		assertThat(spoofedRole.status()).isEqualTo(404);
		assertThat(spoofedQuery.status()).isEqualTo(404);
		assertThat(client.post(paymentsPath(tenantA), "{}").status()).isEqualTo(403);
	}

	// ---------- Trạng thái membership và tenant (fail closed) ----------

	@Test
	@DisplayName("Membership bị thu hồi hoặc tạm khóa thì coi như không phải thành viên (404)")
	void shouldTreatRevokedAndSuspendedMembershipAsNonMember() throws Exception {
		TestHttpClient teacherClient = loggedIn("teacher@example.com");
		TestHttpClient accountantClient = loggedIn("accountant@example.com");
		membershipService.revoke(tenantA, teacher);
		TestPostgres.execute("UPDATE platform.memberships SET status = 'SUSPENDED' WHERE user_id = ?", accountant);

		assertThat(teacherClient.get(studentsPath(tenantA)).status()).isEqualTo(404);
		assertThat(accountantClient.get(studentsPath(tenantA)).status()).isEqualTo(404);
	}

	@Test
	@DisplayName("Tenant không ACTIVE: thành viên nhận 403 TENANT_UNAVAILABLE, người ngoài vẫn chỉ thấy 404 (không lộ trạng thái)")
	void shouldFailClosedWhenTenantNotActive() throws Exception {
		TestHttpClient member = loggedIn("teacher@example.com");
		TestHttpClient stranger = loggedIn("outsider@example.com");

		for (String status : new String[] { "PROVISIONING", "FAILED", "SUSPENDED", "ARCHIVED" }) {
			TestPostgres.execute("UPDATE platform.tenants SET status = ? WHERE id = ?", status, tenantA);

			Response memberResponse = member.get(studentsPath(tenantA));
			assertThat(memberResponse.status()).as(status).isEqualTo(403);
			assertThat(memberResponse.<String>json("$.code")).as(status).isEqualTo("TENANT_UNAVAILABLE");
			assertThat(stranger.get(studentsPath(tenantA)).status()).as(status).isEqualTo(404);
		}
	}

	@Test
	@DisplayName("Đổi role có hiệu lực ngay ở request kế tiếp, không cần đăng nhập lại")
	void shouldApplyRoleChangeImmediately() throws Exception {
		TestHttpClient client = loggedIn("teacher@example.com");
		assertThat(client.post(paymentsPath(tenantA), "{}").status()).isEqualTo(403);

		membershipService.replaceRoles(tenantA, teacher, Set.of(TenantRole.ACCOUNTANT));

		assertThat(client.post(paymentsPath(tenantA), "{}").status()).isEqualTo(200);
		assertThat(client.get(studentsPath(tenantA)).status()).isEqualTo(200);
	}

	@Test
	@DisplayName("Thu hồi membership có hiệu lực ngay dù phiên đăng nhập vẫn còn")
	void shouldApplyRevocationImmediately() throws Exception {
		TestHttpClient client = loggedIn("teacher@example.com");
		assertThat(client.get(studentsPath(tenantA)).status()).isEqualTo(200);

		membershipService.revoke(tenantA, teacher);

		assertThat(client.get(studentsPath(tenantA)).status()).isEqualTo(404);
		assertThat(client.get("/api/v1/auth/me").status()).isEqualTo(200);
	}

	// ---------- Đăng nhập, định dạng ----------

	@Test
	@DisplayName("SEC-001: chưa đăng nhập thì mọi endpoint có kiểm quyền trả 401")
	void shouldReturn401WhenNotLoggedIn() throws Exception {
		TestHttpClient anonymous = new TestHttpClient(port);

		assertThat(anonymous.get(studentsPath(tenantA)).status()).isEqualTo(401);
		assertThat(anonymous.get("/api/v1/platform/probe/tenants").status()).isEqualTo(401);
		assertThat(anonymous.get("/api/v1/auth/memberships").status()).isEqualTo(401);
	}

	@Test
	@DisplayName("tenantId sai định dạng trả 400, không phải 500")
	void shouldReturn400WhenTenantIdMalformed() throws Exception {
		TestHttpClient client = loggedIn("teacher@example.com");

		assertThat(client.get("/api/v1/tenants/khong-phai-uuid/probe/students").status()).isEqualTo(400);
	}

	// ---------- Platform admin (SEC-006) ----------

	@Test
	@DisplayName("SEC-006: PLATFORM_ADMIN vào được API platform nhưng không đọc được dữ liệu của tổ chức (404)")
	void shouldKeepPlatformAdminOutOfTenantData() throws Exception {
		UUID admin = newUser("admin@example.com");
		RbacFixtures.grantPlatformAdmin(admin);
		TestHttpClient client = loggedIn("admin@example.com");

		assertThat(client.get("/api/v1/platform/probe/tenants").status()).isEqualTo(200);
		assertThat(client.get(studentsPath(tenantA)).status()).isEqualTo(404);
	}

	@Test
	@DisplayName("Người không phải quản trị platform (kể cả OWNER của tổ chức) bị 403 ở API platform")
	void shouldDenyPlatformApiForNonAdmins() throws Exception {
		Response ownerTry = loggedIn("owner@example.com").get("/api/v1/platform/probe/tenants");
		Response outsiderTry = loggedIn("outsider@example.com").get("/api/v1/platform/probe/tenants");

		assertThat(ownerTry.status()).isEqualTo(403);
		assertThat(ownerTry.<String>json("$.code")).isEqualTo("ACCESS_DENIED");
		assertThat(outsiderTry.status()).isEqualTo(403);
	}

	// ---------- GET /auth/memberships ----------

	@Test
	@DisplayName("Danh sách tổ chức của tôi chỉ có membership ACTIVE ở tenant ACTIVE, kèm role và permission đúng")
	void shouldListOnlyActiveMembershipsInActiveTenants() throws Exception {
		UUID suspendedTenant = RbacFixtures.createTenant("to-chuc-treo", "SUSPENDED");
		UUID revokedTenant = RbacFixtures.createTenant("to-chuc-thu-hoi", "ACTIVE");
		membershipService.grant(tenantB, teacher, Set.of(TenantRole.OWNER, TenantRole.TEACHER));
		membershipService.grant(suspendedTenant, teacher, Set.of(TenantRole.TEACHER));
		membershipService.grant(revokedTenant, teacher, Set.of(TenantRole.TEACHER));
		membershipService.revoke(revokedTenant, teacher);
		TestHttpClient client = loggedIn("teacher@example.com");

		Response response = client.get("/api/v1/auth/memberships");

		assertThat(response.status()).isEqualTo(200);
		assertThat(response.<List<String>>json("$[*].slug")).containsExactly("to-chuc-a", "to-chuc-b");
		assertThat(response.<List<String>>json("$[*].tenantName")).allMatch(name -> name != null && !name.isBlank());
		assertThat(response.<List<String>>json("$[0].roles")).containsExactly("TEACHER");
		assertThat(response.<List<String>>json("$[0].permissions")).contains("attendance.write")
				.doesNotContain("payment.record", "membership.manage");
		assertThat(response.<List<String>>json("$[1].roles")).containsExactly("OWNER", "TEACHER");
		assertThat(response.<List<String>>json("$[1].permissions")).contains("payment.record", "membership.manage", "attendance.write")
				.doesNotContain("parent.read");
		assertThat(response.body()).doesNotContain(suspendedTenant.toString()).doesNotContain(revokedTenant.toString());
	}

	@Test
	@DisplayName("Người chưa thuộc tổ chức nào nhận danh sách rỗng")
	void shouldReturnEmptyListWhenUserHasNoMembership() throws Exception {
		Response response = loggedIn("outsider@example.com").get("/api/v1/auth/memberships");

		assertThat(response.status()).isEqualTo(200);
		assertThat(response.body()).isEqualTo("[]");
	}

	// ---------- hỗ trợ ----------

	private UUID newUser(String email) {
		return userService.createUser(email, null, "Người dùng thử", PASSWORD).getId();
	}

	private TestHttpClient loggedIn(String email) throws Exception {
		TestHttpClient client = new TestHttpClient(port);
		client.get("/api/v1/auth/csrf");
		Response login = client.post("/api/v1/auth/login",
				"{\"identifier\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}");
		assertThat(login.status()).isEqualTo(200);
		return client;
	}

	private static String studentsPath(UUID tenantId) {
		return "/api/v1/tenants/" + tenantId + "/probe/students";
	}

	private static String paymentsPath(UUID tenantId) {
		return "/api/v1/tenants/" + tenantId + "/probe/payments";
	}

	private static String parentPath(UUID tenantId) {
		return "/api/v1/tenants/" + tenantId + "/probe/parent";
	}

}
