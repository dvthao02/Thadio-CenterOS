package com.classos.platform;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;

import com.classos.identity.account.UserService;
import com.classos.identity.membership.MembershipService;
import com.classos.identity.membership.TenantRole;
import com.classos.support.AbstractIntegrationTest;
import com.classos.support.RbacFixtures;
import com.classos.support.TestHttpClient;
import com.classos.support.TestHttpClient.Response;
import com.classos.support.TestPostgres;

/** PA-04 qua HTTP thật + PostgreSQL thật: tìm tài khoản, khóa, mở, đăng xuất mọi nơi, gỡ MFA. */
class AccountAdminIT extends AbstractIntegrationTest {

	private static final String PASSWORD = "mat-khau-dung-123";
	private static final String BASE = "/api/v1/platform/users";
	private static final String REASON = "{\"reason\":\"REQUESTED_BY_OWNER\"}";

	@Value("${local.server.port}")
	private int port;

	@Autowired
	private UserService userService;

	@Autowired
	private MembershipService membershipService;

	private UUID adminId;
	private UUID userId;
	private TestHttpClient admin;

	@BeforeEach
	void setUp() throws Exception {
		TestPostgres.clearIdentity();
		TestPostgres.clearTenants();
		adminId = userService.createUser("admin@example.com", null, "Quản trị", PASSWORD).getId();
		RbacFixtures.grantPlatformAdmin(adminId);
		userId = userService.createUser("co.lan@example.com", "0901234567", "Cô Lan", PASSWORD).getId();
		admin = loggedIn("admin@example.com");
	}

	@Test
	@DisplayName("Chỉ quản trị platform xem và thao tác được; người khác 403, chưa đăng nhập 401")
	void shouldBeAdminOnly() throws Exception {
		userService.createUser("khac@example.com", null, "Người khác", PASSWORD);
		TestHttpClient other = loggedIn("khac@example.com");
		TestHttpClient anonymous = new TestHttpClient(port);
		anonymous.get("/api/v1/auth/csrf");

		for (String path : List.of(BASE, BASE + "/" + userId)) {
			assertThat(other.get(path).status()).as(path).isEqualTo(403);
			assertThat(anonymous.get(path).status()).as(path).isEqualTo(401);
		}
		for (String action : List.of("disable", "enable", "revoke-sessions", "mfa/reset")) {
			assertThat(other.post(BASE + "/" + userId + "/" + action, REASON).status()).as(action).isEqualTo(403);
			assertThat(anonymous.post(BASE + "/" + userId + "/" + action, REASON).status()).as(action).isEqualTo(401);
		}
		assertThat(status(userId)).isEqualTo("ACTIVE");
	}

	@Test
	@DisplayName("Tìm theo tên, email, số điện thoại; chi tiết có tổ chức và vai trò; không lộ mật khẩu hay token")
	void shouldSearchAndShowAccounts() throws Exception {
		UUID tenant = RbacFixtures.createTenant("lop-co-lan", "ACTIVE");
		membershipService.grant(tenant, userId, Set.of(TenantRole.OWNER, TenantRole.TEACHER));
		loggedIn("co.lan@example.com");

		for (String query : List.of("c%C3%B4%20lan", "co.lan@", "0901234567", "901234")) {
			assertThat(admin.get(BASE + "?q=" + query).<List<String>>json("$.items[*].id")).as(query).containsExactly(userId.toString());
		}
		assertThat(admin.get(BASE + "?q=%25").<List<Object>>json("$.items")).isEmpty();
		assertThat(admin.get(BASE + "?status=DISABLED").<List<Object>>json("$.items")).isEmpty();
		Response page = admin.get(BASE + "?size=1&page=1");
		assertThat(page.<Integer>json("$.totalItems")).isEqualTo(2);
		assertThat(admin.get(BASE + "?size=101").status()).isEqualTo(400);

		Response detail = admin.get(BASE + "/" + userId);
		assertThat(detail.status()).isEqualTo(200);
		assertThat(detail.<String>json("$.phone")).isEqualTo("+84901234567");
		assertThat(detail.<Integer>json("$.activeSessionCount")).isEqualTo(1);
		assertThat(detail.<Boolean>json("$.isCurrentUser")).isFalse();
		assertThat(detail.<List<String>>json("$.memberships[0].roles")).containsExactly("OWNER", "TEACHER");
		assertThat(detail.body() + page.body()).doesNotContainIgnoringCase("password").doesNotContainIgnoringCase("token")
				.doesNotContainIgnoringCase("secret");
		assertThat(admin.get(BASE + "/" + UUID.randomUUID()).status()).isEqualTo(404);
	}

	@Test
	@DisplayName("Khóa có hiệu lực ngay (phiên, đăng nhập, link); mở lại thì đăng nhập được nhưng phiên cũ không sống lại")
	void shouldDisableImmediatelyAndEnable() throws Exception {
		TestHttpClient session = loggedIn("co.lan@example.com");
		String token = admin.post(BASE + "/" + userId + "/password-link", "{}").json("$.token");

		Response disabled = admin.post(BASE + "/" + userId + "/disable", REASON);

		assertThat(disabled.status()).isEqualTo(200);
		assertThat(disabled.<String>json("$.status")).isEqualTo("DISABLED");
		assertThat(disabled.<Integer>json("$.activeSessionCount")).isZero();
		assertThat(session.get("/api/v1/auth/me").status()).isEqualTo(401);
		assertThat(login("co.lan@example.com").status()).isEqualTo(401);
		assertThat(redeem(token).status()).isEqualTo(410);
		assertThat(admin.post(BASE + "/" + userId + "/disable", REASON).status()).isEqualTo(409);
		assertThat(admin.post(BASE + "/" + userId + "/password-link", "{}").status()).isEqualTo(404);

		assertThat(admin.post(BASE + "/" + userId + "/enable", REASON).status()).isEqualTo(200);
		assertThat(login("co.lan@example.com").status()).isEqualTo(200);
		assertThat(session.get("/api/v1/auth/me").status()).isEqualTo(401);
		assertThat(redeem(token).status()).isEqualTo(410);
		assertThat(admin.post(BASE + "/" + userId + "/enable", REASON).status()).isEqualTo(409);
		assertThat(count("SELECT count(*) FROM platform.audit_events WHERE action IN ('user.disabled', 'user.enabled') "
				+ "AND target_id = ? AND actor_user_id = ? AND reason = 'REQUESTED_BY_OWNER'", userId, adminId)).isEqualTo(2);
	}

	@Test
	@DisplayName("Đăng xuất mọi nơi thu hồi phiên; thiếu lý do thì không làm gì")
	void shouldRevokeSessions() throws Exception {
		TestHttpClient first = loggedIn("co.lan@example.com");
		TestHttpClient second = loggedIn("co.lan@example.com");

		assertThat(admin.post(BASE + "/" + userId + "/revoke-sessions", "{}").status()).isEqualTo(400);
		assertThat(first.get("/api/v1/auth/me").status()).isEqualTo(200);
		assertThat(admin.post(BASE + "/" + userId + "/revoke-sessions", REASON).status()).isEqualTo(200);

		assertThat(first.get("/api/v1/auth/me").status()).isEqualTo(401);
		assertThat(second.get("/api/v1/auth/me").status()).isEqualTo(401);
		assertThat(count("SELECT count(*) FROM platform.audit_events WHERE action = 'user.sessions_revoked' AND target_id = ?", userId))
				.isEqualTo(1);
	}

	@Test
	@DisplayName("Gỡ MFA: đăng nhập lại chỉ cần mật khẩu; chưa bật MFA thì 409")
	void shouldResetMfa() throws Exception {
		assertThat(admin.post(BASE + "/" + userId + "/mfa/reset", REASON).status()).isEqualTo(409);
		enableMfa(userId);
		assertThat(login("co.lan@example.com").<String>json("$.code")).isEqualTo("MFA_REQUIRED");

		Response reset = admin.post(BASE + "/" + userId + "/mfa/reset", REASON);

		assertThat(reset.status()).isEqualTo(200);
		assertThat(reset.<Boolean>json("$.hasMfa")).isFalse();
		assertThat(login("co.lan@example.com").status()).isEqualTo(200);
		assertThat(count("SELECT count(*) FROM platform.audit_events WHERE action = 'user.mfa_reset' AND target_id = ? AND actor_user_id = ?",
				userId, adminId)).isEqualTo(1);
	}

	@Test
	@DisplayName("Không tự thao tác trên mình; không gỡ MFA hay lấy tài khoản quản trị khác; khóa được quản trị khác")
	void shouldProtectAdminAccounts() throws Exception {
		for (String action : List.of("disable", "enable", "revoke-sessions", "mfa/reset")) {
			assertThat(admin.post(BASE + "/" + adminId + "/" + action, REASON).status()).as(action).isEqualTo(409);
		}
		assertThat(admin.get(BASE + "/" + adminId).<Boolean>json("$.isCurrentUser")).isTrue();

		UUID second = userService.createUser("admin2@example.com", null, "Quản trị 2", PASSWORD).getId();
		RbacFixtures.grantPlatformAdmin(second);
		enableMfa(second);
		assertThat(admin.post(BASE + "/" + second + "/mfa/reset", REASON).status()).isEqualTo(409);
		assertThat(admin.post(BASE + "/" + second + "/password-link", "{}").status()).isEqualTo(409);
		assertThat(admin.post(BASE + "/" + second + "/disable", REASON).status()).isEqualTo(200);
		assertThat(status(adminId)).isEqualTo("ACTIVE");
	}

	@Test
	@DisplayName("Hai quản trị khóa lẫn nhau cùng lúc: chỉ một bên thành công, luôn còn một quản trị")
	void shouldKeepOneAdminWhenTwoDisableEachOther() throws Exception {
		UUID second = userService.createUser("admin2@example.com", null, "Quản trị 2", PASSWORD).getId();
		RbacFixtures.grantPlatformAdmin(second);

		for (int round = 0; round < 5; round++) {
			TestHttpClient first = loggedIn("admin@example.com");
			TestHttpClient other = loggedIn("admin2@example.com");
			ExecutorService pool = Executors.newFixedThreadPool(2);
			CountDownLatch start = new CountDownLatch(1);
			List<Future<Integer>> results = new ArrayList<>();
			results.add(pool.submit(() -> {
				start.await();
				return first.post(BASE + "/" + second + "/disable", REASON).status();
			}));
			results.add(pool.submit(() -> {
				start.await();
				return other.post(BASE + "/" + adminId + "/disable", REASON).status();
			}));
			start.countDown();
			List<Integer> statuses = new ArrayList<>();
			for (Future<Integer> result : results) {
				statuses.add(result.get());
			}
			pool.shutdown();

			assertThat(statuses.stream().filter(code -> code == 200).count()).as(statuses.toString()).isEqualTo(1);
			assertThat(count("SELECT count(*) FROM platform.users WHERE status = 'ACTIVE' AND id IN (?, ?)", adminId, second)).isEqualTo(1);

			TestPostgres.execute("UPDATE platform.users SET status = 'ACTIVE'");
		}
	}

	private void enableMfa(UUID id) throws SQLException {
		TestPostgres.execute("INSERT INTO platform.user_mfa (user_id, secret_cipher, confirmed_at) "
				+ "VALUES (?, 'bi-mat-gia-khong-giai-ma-trong-test', now())", id);
	}

	private Response login(String email) throws Exception {
		TestHttpClient client = new TestHttpClient(port);
		client.get("/api/v1/auth/csrf");
		return client.post("/api/v1/auth/login", "{\"identifier\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}");
	}

	private TestHttpClient loggedIn(String email) throws Exception {
		TestHttpClient client = new TestHttpClient(port);
		client.get("/api/v1/auth/csrf");
		Response response = client.post("/api/v1/auth/login", "{\"identifier\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}");
		assertThat(response.status()).isEqualTo(200);
		return client;
	}

	private Response redeem(String token) throws Exception {
		TestHttpClient client = new TestHttpClient(port);
		client.get("/api/v1/auth/csrf");
		return client.post("/api/v1/auth/password-link", "{\"token\":\"" + token + "\",\"newPassword\":\"mat-khau-moi-67890\"}");
	}

	private static String status(UUID id) throws SQLException {
		return (String) TestPostgres.scalar("SELECT status FROM platform.users WHERE id = ?", id);
	}

	private static int count(String sql, Object... params) throws SQLException {
		return ((Number) TestPostgres.scalar(sql, params)).intValue();
	}

}
