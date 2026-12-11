package com.classos.management;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.SQLException;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;

import com.classos.identity.account.UserService;
import com.classos.identity.membership.MembershipService;
import com.classos.identity.membership.TenantRole;
import com.classos.support.AbstractTenantIT;
import com.classos.support.TestHttpClient;
import com.classos.support.TestHttpClient.Response;
import com.classos.support.TestPostgres;

/** Trung tâm cấp lại mật khẩu bằng link: chỉ cho tài khoản không mở được gì ngoài trung tâm đó và không mạnh hơn người cấp. */
class CenterPasswordLinkIT extends AbstractTenantIT {

	private static final String PASSWORD = "mat-khau-dung-123";
	private static final String NEW_PASSWORD = "mat-khau-moi-67890";
	private static final String CONFIRM = "{\"password\":\"" + PASSWORD + "\"}";

	@Value("${local.server.port}")
	private int port;

	@Autowired
	private UserService userService;

	@Autowired
	private MembershipService membershipService;

	private ProvisionedTenant a;
	private ProvisionedTenant b;
	private TestHttpClient ownerA;

	@BeforeEach
	void setUp() throws Exception {
		TestPostgres.clearIdentity();
		TestPostgres.clearTenants();
		a = provisionTenant("to-chuc-a", "chu.a@example.com");
		b = provisionTenant("to-chuc-b", "chu.b@example.com");
		ownerA = loggedIn("chu.a@example.com", PASSWORD);
	}

	@Test
	@DisplayName("OWNER nhập lại mật khẩu thì cấp được link cho nhân sự; người đó đặt mật khẩu mới và đăng nhập; audit ghi trung tâm")
	void shouldIssueLinkForStaff() throws Exception {
		UUID teacher = member(a, "gv@example.com", TenantRole.TEACHER);

		Response wrong = ownerA.post(staffLink(a, teacher), "{\"password\":\"sai-mat-khau-000\"}");
		assertThat(wrong.status()).isEqualTo(400);
		assertThat(links()).isZero();

		Response issued = ownerA.post(staffLink(a, teacher), CONFIRM);
		assertThat(issued.status()).isEqualTo(201);

		assertThat(redeem(issued.json("$.token")).status()).isEqualTo(204);
		loggedIn("gv@example.com", NEW_PASSWORD);
		assertThat(TestPostgres.scalar("SELECT count(*) FROM platform.audit_events WHERE action = 'user.password_link_issued' AND tenant_id = ?", a.id()))
				.isEqualTo(1L);
	}

	@Test
	@DisplayName("Không cấp link cho chính mình, chủ sở hữu khác, người ngoài trung tâm, hay tài khoản còn dùng ở trung tâm khác")
	void shouldRefuseAccountsTheCenterDoesNotOwn() throws Exception {
		UUID self = userId("chu.a@example.com");
		UUID otherOwner = member(a, "dong.chu@example.com", TenantRole.OWNER);
		UUID outsider = userId("chu.b@example.com");
		UUID shared = member(a, "chung@example.com", TenantRole.ACCOUNTANT);
		membershipService.grant(b.id(), shared, Set.of(TenantRole.TEACHER));

		for (UUID target : new UUID[] { self, otherOwner, outsider, shared }) {
			assertThat(ownerA.post(staffLink(a, target), CONFIRM).status()).as("target %s", target).isEqualTo(409);
		}
		assertThat(links()).isZero();
	}

	@Test
	@DisplayName("Quản lý cấp link cho tài khoản chỉ là phụ huynh; phụ huynh kiêm nhân sự thì không; giáo viên không có quyền")
	void shouldIssueLinkForGuardianOnlyAccounts() throws Exception {
		member(a, "ql@example.com", TenantRole.MANAGER);
		member(a, "gv@example.com", TenantRole.TEACHER);
		String parent = guardianWithAccount("Mẹ của An", "me@example.com");
		TestHttpClient manager = loggedIn("ql@example.com", PASSWORD);

		assertThat(loggedIn("gv@example.com", PASSWORD).post(guardianLink(a, parent), CONFIRM).status()).isEqualTo(403);

		Response issued = manager.post(guardianLink(a, parent), CONFIRM);
		assertThat(issued.status()).isEqualTo(201);
		assertThat(redeem(issued.json("$.token")).status()).isEqualTo(204);

		membershipService.replaceRoles(a.id(), userId("me@example.com"), Set.of(TenantRole.GUARDIAN, TenantRole.TEACHER));
		assertThat(manager.post(guardianLink(a, parent), CONFIRM).status()).isEqualTo(409);

		String noAccount = ownerA.post(base(a) + "/guardians", "{\"fullName\":\"Chưa có tài khoản\"}").json("$.id");
		assertThat(manager.post(guardianLink(a, noAccount), CONFIRM).status()).isEqualTo(409);
	}

	@Test
	@DisplayName("Link đã cấp mất hiệu lực khi tài khoản được thêm quyền ở nơi khác hoặc được nâng thành chủ sở hữu")
	void shouldVoidLinkWhenAccountGainsAccess() throws Exception {
		UUID first = member(a, "mot@example.com", TenantRole.TEACHER);
		UUID second = member(a, "hai@example.com", TenantRole.MANAGER);
		String firstToken = ownerA.post(staffLink(a, first), CONFIRM).json("$.token");
		String secondToken = ownerA.post(staffLink(a, second), CONFIRM).json("$.token");

		membershipService.grant(b.id(), first, Set.of(TenantRole.TEACHER));
		membershipService.addOwner(a.id(), second);

		assertThat(redeem(firstToken).status()).isEqualTo(410);
		assertThat(redeem(secondToken).status()).isEqualTo(410);
		loggedIn("mot@example.com", PASSWORD);
	}

	private UUID member(ProvisionedTenant tenant, String email, TenantRole role) {
		UUID id = userService.createUser(email, null, email, PASSWORD).getId();
		membershipService.grant(tenant.id(), id, Set.of(role));
		return id;
	}

	private UUID userId(String email) {
		return userService.findActiveByIdentifier(email).orElseThrow().getId();
	}

	private String guardianWithAccount(String name, String email) throws Exception {
		String guardian = ownerA.post(base(a) + "/guardians", "{\"fullName\":\"" + name + "\"}").json("$.id");
		assertThat(ownerA.post(base(a) + "/guardians/" + guardian + "/account",
				"{\"identifier\":\"" + email + "\",\"initialPassword\":\"" + PASSWORD + "\"}").status()).isEqualTo(201);
		return guardian;
	}

	private TestHttpClient loggedIn(String email, String password) throws Exception {
		TestHttpClient client = new TestHttpClient(port);
		client.get("/api/v1/auth/csrf");
		Response login = client.post("/api/v1/auth/login", "{\"identifier\":\"" + email + "\",\"password\":\"" + password + "\"}");
		assertThat(login.status()).isEqualTo(200);
		return client;
	}

	private Response redeem(String token) throws Exception {
		TestHttpClient client = new TestHttpClient(port);
		client.get("/api/v1/auth/csrf");
		return client.post("/api/v1/auth/password-link", "{\"token\":\"" + token + "\",\"newPassword\":\"" + NEW_PASSWORD + "\"}");
	}

	private static long links() throws SQLException {
		return ((Number) TestPostgres.scalar("SELECT count(*) FROM platform.password_links")).longValue();
	}

	private static String base(ProvisionedTenant tenant) {
		return "/api/v1/tenants/" + tenant.id();
	}

	private static String staffLink(ProvisionedTenant tenant, UUID userId) {
		return base(tenant) + "/members/" + userId + "/password-link";
	}

	private static String guardianLink(ProvisionedTenant tenant, String guardianId) {
		return base(tenant) + "/guardians/" + guardianId + "/account/password-link";
	}

}
