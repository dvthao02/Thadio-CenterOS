package com.classos.platform;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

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

/** PA-02: link đặt mật khẩu dùng một lần do quản trị platform cấp. */
class PasswordLinkApiIT extends AbstractIntegrationTest {

	private static final String OLD = "mat-khau-cu-12345";
	private static final String NEW = "mat-khau-moi-67890";

	@Value("${local.server.port}")
	private int port;

	@Autowired
	private UserService userService;

	private UUID adminId;
	private UUID ownerId;
	private TestHttpClient admin;

	@BeforeEach
	void setUp() throws Exception {
		TestPostgres.clearIdentity();
		TestPostgres.clearTenants();
		adminId = userService.createUser("admin@example.com", null, "Quản trị", OLD).getId();
		RbacFixtures.grantPlatformAdmin(adminId);
		ownerId = userService.createUser("chu@example.com", null, "Chủ lớp", OLD).getId();
		admin = loggedIn("admin@example.com", OLD);
	}

	@Test
	@DisplayName("Dùng link: mật khẩu mới có hiệu lực, mật khẩu cũ và phiên cũ bị loại, DB chỉ lưu băm, có audit")
	void shouldResetPasswordThroughLink() throws Exception {
		TestHttpClient oldSession = loggedIn("chu@example.com", OLD);

		Response issued = admin.post(issuePath(ownerId), "{}");
		assertThat(issued.status()).isEqualTo(201);
		assertThat(issued.headers().firstValue("Cache-Control").orElse("")).contains("no-store");
		String token = issued.json("$.token");
		assertThat(token).hasSize(43);
		assertThat(count("SELECT count(*) FROM platform.password_links WHERE token_hash = sha256(convert_to(?, 'UTF8'))", token)).isEqualTo(1);

		assertThat(redeem(token, NEW).status()).isEqualTo(204);

		assertThat(oldSession.get("/api/v1/auth/me").status()).isEqualTo(401);
		assertThat(login("chu@example.com", OLD).status()).isEqualTo(401);
		assertThat(login("chu@example.com", NEW).status()).isEqualTo(200);
		assertThat(count("SELECT count(*) FROM platform.audit_events WHERE action = 'user.password_link_issued' AND target_id = ? AND actor_user_id = ?", ownerId, adminId)).isEqualTo(1);
		assertThat(count("SELECT count(*) FROM platform.audit_events WHERE action = 'user.password_reset_by_link' AND target_id = ?", ownerId)).isEqualTo(1);
	}

	@Test
	@DisplayName("Link chỉ dùng một lần; cấp link mới thu hồi link cũ; link hết hạn và link bịa đều bị từ chối như nhau")
	void shouldRejectSpentReplacedExpiredAndUnknownLinks() throws Exception {
		String first = token(ownerId);
		String second = token(ownerId);
		assertRejected(redeem(first, NEW));
		assertThat(redeem(second, NEW).status()).isEqualTo(204);
		assertRejected(redeem(second, "mat-khau-khac-99999"));

		String expired = token(ownerId);
		TestPostgres.execute("UPDATE platform.password_links SET expires_at = now() - interval '1 second' WHERE used_at IS NULL AND revoked_at IS NULL");
		assertRejected(redeem(expired, "mat-khau-khac-99999"));
		assertRejected(redeem("A".repeat(43), "mat-khau-khac-99999"));
		assertThat(login("chu@example.com", NEW).status()).isEqualTo(200);
	}

	@Test
	@DisplayName("Mật khẩu không đạt thì link vẫn dùng được; link cũng gỡ khóa đăng nhập do nhập sai nhiều lần")
	void shouldKeepLinkOnWeakPasswordAndUnlockAccount() throws Exception {
		for (int i = 0; i < 5; i++) {
			login("chu@example.com", "sai-mat-khau-000");
		}
		assertThat(login("chu@example.com", OLD).status()).isEqualTo(401);
		String token = token(ownerId);

		assertThat(redeem(token, "ngan").status()).isEqualTo(400);
		assertThat(redeem(token, NEW).status()).isEqualTo(204);
		assertThat(login("chu@example.com", NEW).status()).isEqualTo(200);
	}

	@Test
	@DisplayName("Tự đổi mật khẩu thì link đang mở không còn dùng được")
	void shouldRevokeOpenLinkWhenOwnerChangesPassword() throws Exception {
		String token = token(ownerId);
		TestHttpClient owner = loggedIn("chu@example.com", OLD);
		assertThat(owner.post("/api/v1/auth/change-password", "{\"currentPassword\":\"" + OLD + "\",\"newPassword\":\"" + NEW + "\"}").status()).isEqualTo(204);

		assertRejected(redeem(token, "mat-khau-khac-99999"));
	}

	@Test
	@DisplayName("Chỉ quản trị platform cấp được link; không cấp cho tài khoản quản trị, tài khoản không có hoặc đã vô hiệu")
	void shouldRestrictWhoCanBeIssuedALink() throws Exception {
		TestHttpClient anonymous = new TestHttpClient(port);
		anonymous.get("/api/v1/auth/csrf");
		assertThat(anonymous.post(issuePath(ownerId), "{}").status()).isEqualTo(401);
		assertThat(loggedIn("chu@example.com", OLD).post(issuePath(adminId), "{}").status()).isEqualTo(403);

		assertThat(admin.post(issuePath(adminId), "{}").status()).isEqualTo(409);
		assertThat(admin.post(issuePath(UUID.randomUUID()), "{}").status()).isEqualTo(404);

		String token = token(ownerId);
		TestPostgres.execute("UPDATE platform.users SET status = 'DISABLED' WHERE id = ?", ownerId);
		assertThat(admin.post(issuePath(ownerId), "{}").status()).isEqualTo(404);
		assertRejected(redeem(token, NEW));
		assertThat(count("SELECT count(*) FROM platform.password_links WHERE user_id = ?", adminId)).isZero();
	}

	@Test
	@DisplayName("Đổi mật khẩu bằng link vẫn cần mã CSRF")
	void shouldRequireCsrfToRedeem() throws Exception {
		String token = token(ownerId);
		TestHttpClient noCsrf = new TestHttpClient(port);

		assertThat(noCsrf.post("/api/v1/auth/password-link", body(token, NEW)).status()).isEqualTo(403);
		assertThat(login("chu@example.com", OLD).status()).isEqualTo(200);
	}

	@Test
	@DisplayName("Hai yêu cầu cùng một link cùng lúc: đúng một yêu cầu thành công")
	void shouldLetOnlyOneConcurrentRedeemWin() throws Exception {
		try (var executor = Executors.newFixedThreadPool(2)) {
			for (int round = 0; round < 3; round++) {
				String token = token(ownerId);
				CountDownLatch start = new CountDownLatch(1);
				List<Future<Integer>> results = new java.util.ArrayList<>();
				for (int i = 0; i < 2; i++) {
					TestHttpClient client = new TestHttpClient(port);
					client.get("/api/v1/auth/csrf");
					String requested = "mat-khau-vong-" + round + "-" + i;
					results.add(executor.submit(() -> {
						start.await();
						return client.post("/api/v1/auth/password-link", body(token, requested)).status();
					}));
				}
				start.countDown();

				assertThat(List.of(results.get(0).get(), results.get(1).get())).containsExactlyInAnyOrder(204, 410);
			}
		}
	}

	private void assertRejected(Response response) {
		assertThat(response.status()).isEqualTo(410);
		assertThat(response.<String>json("$.code")).isEqualTo("PASSWORD_LINK_INVALID");
	}

	private String token(UUID userId) throws Exception {
		Response issued = admin.post(issuePath(userId), "{}");
		assertThat(issued.status()).isEqualTo(201);
		return issued.json("$.token");
	}

	private Response redeem(String token, String password) throws Exception {
		TestHttpClient client = new TestHttpClient(port);
		client.get("/api/v1/auth/csrf");
		return client.post("/api/v1/auth/password-link", body(token, password));
	}

	private Response login(String email, String password) throws Exception {
		TestHttpClient client = new TestHttpClient(port);
		client.get("/api/v1/auth/csrf");
		return client.post("/api/v1/auth/login", "{\"identifier\":\"" + email + "\",\"password\":\"" + password + "\"}");
	}

	private TestHttpClient loggedIn(String email, String password) throws Exception {
		TestHttpClient client = new TestHttpClient(port);
		client.get("/api/v1/auth/csrf");
		assertThat(client.post("/api/v1/auth/login", "{\"identifier\":\"" + email + "\",\"password\":\"" + password + "\"}").status()).isEqualTo(200);
		return client;
	}

	private static String issuePath(UUID userId) {
		return "/api/v1/platform/users/" + userId + "/password-link";
	}

	private static String body(String token, String password) {
		return "{\"token\":\"" + token + "\",\"newPassword\":\"" + password + "\"}";
	}

	private static long count(String sql, Object... params) throws Exception {
		return ((Number) TestPostgres.scalar(sql, params)).longValue();
	}

}
