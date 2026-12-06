package com.classos.identity.account;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.SQLException;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;

import com.classos.support.AbstractIntegrationTest;
import com.classos.support.TestHttpClient;
import com.classos.support.TestHttpClient.Response;
import com.classos.support.TestPostgres;

/** Luồng đăng nhập thật qua HTTP: cookie, CSRF, khóa tạm, phiên hết hạn (SEC-001 và kiểm thử ADR-009). */
class AuthIT extends AbstractIntegrationTest {

	private static final String EMAIL = "giao.vien@example.com";
	private static final String PHONE_LOCAL = "0901234567";
	private static final String PASSWORD = "mat-khau-dung-123";
	private static final String SESSION_COOKIE = "classos_session";

	@Value("${local.server.port}")
	private int port;

	@Autowired
	private UserService userService;

	private TestHttpClient client;

	@BeforeEach
	void setUp() throws SQLException {
		TestPostgres.clearIdentity();
		userService.createUser(EMAIL, PHONE_LOCAL, "Cô Hoa", PASSWORD);
		client = new TestHttpClient(port);
	}

	// ---------- SEC-001: không đăng nhập thì không vào được API riêng tư ----------

	@Test
	@DisplayName("SEC-001: API riêng tư khi chưa đăng nhập trả 401 Problem Details có code và traceId")
	void shouldReturn401WhenPrivateApiCalledWithoutLogin() throws Exception {
		Response response = client.get("/api/v1/tenants");

		assertThat(response.status()).isEqualTo(401);
		assertThat(response.contentType()).contains("application/problem+json");
		assertThat(response.<String>json("$.code")).isEqualTo("UNAUTHENTICATED");
		assertThat(response.<String>json("$.traceId")).isNotBlank();
	}

	@Test
	@DisplayName("/me khi chưa đăng nhập trả 401; cookie phiên rác cũng trả 401")
	void shouldReturn401WhenMeCalledWithoutValidSession() throws Exception {
		assertThat(client.get("/api/v1/auth/me").status()).isEqualTo(401);

		client.setCookie(SESSION_COOKIE, "khong-phai-token-hop-le");
		assertThat(client.get("/api/v1/auth/me").status()).isEqualTo(401);

		client.setCookie(SESSION_COOKIE, "A".repeat(43));
		assertThat(client.get("/api/v1/auth/me").status()).isEqualTo(401);
	}

	// ---------- CSRF ----------

	@Test
	@DisplayName("Endpoint CSRF cấp cookie XSRF-TOKEN đọc được bằng JS, Secure và SameSite=Lax")
	void shouldIssueCsrfCookieWhenCsrfEndpointCalled() throws Exception {
		Response response = client.get("/api/v1/auth/csrf");

		assertThat(response.status()).isEqualTo(204);
		String cookie = response.setCookie("XSRF-TOKEN");
		assertThat(cookie).isNotNull().contains("Secure").contains("SameSite=Lax").contains("Path=/");
		assertThat(cookie).doesNotContain("HttpOnly");
	}

	@Test
	@DisplayName("Đăng nhập thiếu CSRF bị từ chối 403 CSRF_REJECTED, và không tạo phiên")
	void shouldRejectLoginWhenCsrfTokenMissing() throws Exception {
		Response response = client.postWithoutCsrf("/api/v1/auth/login", loginJson(EMAIL, PASSWORD));

		assertThat(response.status()).isEqualTo(403);
		assertThat(response.<String>json("$.code")).isEqualTo("CSRF_REJECTED");
		assertThat(sessionCount()).isZero();
	}

	@Test
	@DisplayName("Đăng nhập gửi CSRF sai bị từ chối 403")
	void shouldRejectLoginWhenCsrfTokenWrong() throws Exception {
		client.get("/api/v1/auth/csrf");

		Response response = client.postWithCsrfHeader("/api/v1/auth/login", loginJson(EMAIL, PASSWORD), "gia-tri-sai");

		assertThat(response.status()).isEqualTo(403);
	}

	@Test
	@DisplayName("Đăng xuất thiếu CSRF bị từ chối 403 và phiên vẫn còn")
	void shouldRejectLogoutWhenCsrfTokenMissing() throws Exception {
		login(EMAIL, PASSWORD);

		Response response = client.postWithoutCsrf("/api/v1/auth/logout", "{}");

		assertThat(response.status()).isEqualTo(403);
		assertThat(client.get("/api/v1/auth/me").status()).isEqualTo(200);
	}

	@Test
	@DisplayName("Cookie CSRF không bị xóa sau các request đã đăng nhập: ghi nhiều lần liên tiếp chỉ cần một token")
	void shouldKeepCsrfCookieAcrossAuthenticatedRequests() throws Exception {
		login(EMAIL, PASSWORD);
		String csrfAfterLogin = client.cookie("XSRF-TOKEN");

		Response me = client.get("/api/v1/auth/me");
		Response firstWrite = client.post("/api/v1/auth/login", loginJson(EMAIL, PASSWORD));
		Response secondWrite = client.post("/api/v1/auth/login", loginJson(EMAIL, PASSWORD));

		assertThat(me.setCookie("XSRF-TOKEN")).isNull();
		assertThat(client.cookie("XSRF-TOKEN")).isEqualTo(csrfAfterLogin);
		// Cả hai lần ghi liên tiếp đều qua CsrfFilter với cùng một token.
		assertThat(firstWrite.status()).isEqualTo(200);
		assertThat(secondWrite.status()).isEqualTo(200);
	}

	// ---------- Đăng nhập thành công ----------

	@Test
	@DisplayName("Đăng nhập bằng email: 200, trả thông tin tài khoản, không lộ mật khẩu hay băm")
	void shouldLoginWhenEmailAndPasswordCorrect() throws Exception {
		Response response = login(EMAIL, PASSWORD);

		assertThat(response.status()).isEqualTo(200);
		assertThat(response.<String>json("$.displayName")).isEqualTo("Cô Hoa");
		assertThat(response.<String>json("$.email")).isEqualTo(EMAIL);
		assertThat(response.<String>json("$.phone")).isEqualTo("+84901234567");
		assertThat(response.body()).doesNotContain(PASSWORD).doesNotContain("bcrypt").doesNotContain("password");
	}

	@Test
	@DisplayName("Đăng nhập bằng số điện thoại viết kiểu 0901234567 và email viết hoa đều thành công")
	void shouldLoginWhenPhoneOrUppercaseEmailUsed() throws Exception {
		assertThat(login(PHONE_LOCAL, PASSWORD).status()).isEqualTo(200);
		assertThat(login("  GIAO.VIEN@Example.com ", PASSWORD).status()).isEqualTo(200);
		assertThat(login("+84 901 234 567", PASSWORD).status()).isEqualTo(200);
	}

	@Test
	@DisplayName("Cookie phiên là HttpOnly, Secure, SameSite=Lax, Path=/ và sống 90 ngày")
	void shouldSetHardenedSessionCookieWhenLoggedIn() throws Exception {
		Response response = login(EMAIL, PASSWORD);

		String cookie = response.setCookie(SESSION_COOKIE);
		assertThat(cookie).isNotNull().contains("HttpOnly").contains("Secure").contains("SameSite=Lax")
				.contains("Path=/").contains("Max-Age=7776000");
	}

	@Test
	@DisplayName("Có phiên thì /me trả đúng tài khoản")
	void shouldReturnCurrentUserWhenSessionValid() throws Exception {
		login(EMAIL, PASSWORD);

		Response me = client.get("/api/v1/auth/me");

		assertThat(me.status()).isEqualTo(200);
		assertThat(me.<String>json("$.email")).isEqualTo(EMAIL);
	}

	@Test
	@DisplayName("Mỗi lần đăng nhập sinh token mới (chống session fixation) và các phiên độc lập nhau")
	void shouldIssueNewTokenOnEachLogin() throws Exception {
		login(EMAIL, PASSWORD);
		String first = client.cookie(SESSION_COOKIE);
		login(EMAIL, PASSWORD);
		String second = client.cookie(SESSION_COOKIE);

		assertThat(first).isNotEqualTo(second);
		assertThat(sessionCount()).isEqualTo(2);
		client.setCookie(SESSION_COOKIE, first);
		assertThat(client.get("/api/v1/auth/me").status()).isEqualTo(200);
	}

	@Test
	@DisplayName("DB chỉ lưu SHA-256 của token và băm bcrypt của mật khẩu, không lưu bản thô")
	void shouldNeverStoreRawTokenOrPassword() throws Exception {
		login(EMAIL, PASSWORD);
		String token = client.cookie(SESSION_COOKIE);

		Object matchingHashes = TestPostgres.scalar(
				"SELECT count(*) FROM platform.sessions WHERE token_hash = sha256(convert_to(?, 'UTF8'))", token);
		assertThat(((Number) matchingHashes).intValue()).isEqualTo(1);

		String storedHash = (String) TestPostgres.scalar("SELECT password_hash FROM platform.credentials LIMIT 1");
		assertThat(storedHash).startsWith("{bcrypt}").doesNotContain(PASSWORD);
	}

	// ---------- Đăng nhập thất bại ----------

	@Test
	@DisplayName("Sai mật khẩu, không có tài khoản, tài khoản bị vô hiệu: cùng một phản hồi 401 INVALID_CREDENTIALS")
	void shouldGiveIdenticalResponseForAllLoginFailures() throws Exception {
		userService.createUser("bi.khoa@example.com", null, "Bị vô hiệu", PASSWORD);
		TestPostgres.execute("UPDATE platform.users SET status = 'DISABLED' WHERE email = 'bi.khoa@example.com'");

		Response wrongPassword = login(EMAIL, "sai-mat-khau-123");
		Response unknownUser = login("khong.co@example.com", PASSWORD);
		Response unknownPhone = login("0999999999", PASSWORD);
		Response disabled = login("bi.khoa@example.com", PASSWORD);

		for (Response response : new Response[] { wrongPassword, unknownUser, unknownPhone, disabled }) {
			assertThat(response.status()).isEqualTo(401);
			assertThat(response.<String>json("$.code")).isEqualTo("INVALID_CREDENTIALS");
			assertThat(response.<String>json("$.detail")).isEqualTo(wrongPassword.<String>json("$.detail"));
			assertThat(response.setCookie(SESSION_COOKIE)).isNull();
		}
		assertThat(sessionCount()).isZero();
	}

	@Test
	@DisplayName("Mật khẩu dài hơn 72 byte luôn bị từ chối 401 (không gây lỗi 500)")
	void shouldRejectOverlongPasswordWithoutServerError() throws Exception {
		Response response = login(EMAIL, "a".repeat(100));

		assertThat(response.status()).isEqualTo(401);
		assertThat(response.<String>json("$.code")).isEqualTo("INVALID_CREDENTIALS");
	}

	@Test
	@DisplayName("Thiếu identifier hoặc mật khẩu trả 400 VALIDATION_FAILED")
	void shouldReturn400WhenLoginBodyInvalid() throws Exception {
		client.get("/api/v1/auth/csrf");

		Response blank = client.post("/api/v1/auth/login", "{\"identifier\":\"\",\"password\":\"\"}");

		assertThat(blank.status()).isEqualTo(400);
		assertThat(blank.<String>json("$.code")).isEqualTo("VALIDATION_FAILED");
	}

	// ---------- Khóa tạm ----------

	@Test
	@DisplayName("Sai 5 lần liên tiếp thì khóa: mật khẩu đúng cũng bị từ chối và không tăng thêm bộ đếm")
	void shouldLockAccountAfterFiveFailedLogins() throws Exception {
		for (int i = 0; i < 5; i++) {
			assertThat(login(EMAIL, "sai-mat-khau-" + i).status()).isEqualTo(401);
		}

		Response correctButLocked = login(EMAIL, PASSWORD);

		assertThat(correctButLocked.status()).isEqualTo(401);
		assertThat(correctButLocked.<String>json("$.code")).isEqualTo("INVALID_CREDENTIALS");
		assertThat(failedAttempts()).isEqualTo(5);
		assertThat(TestPostgres.scalar("SELECT locked_until IS NOT NULL FROM platform.credentials")).isEqualTo(true);
		assertThat(TestPostgres.scalar("SELECT locked_until > now() + interval '14 minutes' FROM platform.credentials"))
				.isEqualTo(true);
		assertThat(sessionCount()).isZero();
	}

	@Test
	@DisplayName("Hết thời gian khóa thì đăng nhập đúng được và bộ đếm về 0")
	void shouldAllowLoginWhenLockExpired() throws Exception {
		for (int i = 0; i < 5; i++) {
			login(EMAIL, "sai-mat-khau-" + i);
		}
		TestPostgres.execute("UPDATE platform.credentials SET locked_until = now() - interval '1 minute'");

		Response response = login(EMAIL, PASSWORD);

		assertThat(response.status()).isEqualTo(200);
		assertThat(failedAttempts()).isZero();
		assertThat(TestPostgres.scalar("SELECT locked_until IS NULL FROM platform.credentials")).isEqualTo(true);
	}

	@Test
	@DisplayName("Hết khóa rồi sai tiếp chỉ tính là lần sai thứ nhất, không khóa lại ngay")
	void shouldRestartCountingWhenLockExpiredAndPasswordWrong() throws Exception {
		for (int i = 0; i < 5; i++) {
			login(EMAIL, "sai-mat-khau-" + i);
		}
		TestPostgres.execute("UPDATE platform.credentials SET locked_until = now() - interval '1 minute'");

		login(EMAIL, "lai-sai-mat-khau");

		assertThat(failedAttempts()).isEqualTo(1);
		assertThat(TestPostgres.scalar("SELECT locked_until IS NULL FROM platform.credentials")).isEqualTo(true);
	}

	@Test
	@DisplayName("Đăng nhập đúng giữa chừng đặt lại bộ đếm sai")
	void shouldResetFailedAttemptsWhenLoginSucceeds() throws Exception {
		login(EMAIL, "sai-1");
		login(EMAIL, "sai-2");
		login(EMAIL, "sai-3");
		assertThat(failedAttempts()).isEqualTo(3);

		assertThat(login(EMAIL, PASSWORD).status()).isEqualTo(200);

		assertThat(failedAttempts()).isZero();
	}

	// ---------- Đăng xuất và hết hạn ----------

	@Test
	@DisplayName("Đăng xuất thu hồi phiên: cookie cũ dùng lại bị 401, cookie được xóa ở trình duyệt")
	void shouldRevokeSessionWhenLoggedOut() throws Exception {
		login(EMAIL, PASSWORD);
		String oldToken = client.cookie(SESSION_COOKIE);

		Response logout = client.post("/api/v1/auth/logout", "{}");

		assertThat(logout.status()).isEqualTo(204);
		assertThat(logout.setCookie(SESSION_COOKIE)).contains("Max-Age=0");
		client.setCookie(SESSION_COOKIE, oldToken);
		assertThat(client.get("/api/v1/auth/me").status()).isEqualTo(401);
		assertThat(TestPostgres.scalar("SELECT revoked_at IS NOT NULL FROM platform.sessions")).isEqualTo(true);
	}

	@Test
	@DisplayName("Đăng xuất khi chưa đăng nhập trả 401")
	void shouldReturn401WhenLogoutWithoutSession() throws Exception {
		client.get("/api/v1/auth/csrf");

		assertThat(client.post("/api/v1/auth/logout", "{}").status()).isEqualTo(401);
	}

	@Test
	@DisplayName("Phiên hết hạn do không dùng thì bị 401")
	void shouldRejectSessionWhenIdleExpired() throws Exception {
		login(EMAIL, PASSWORD);
		TestPostgres.execute("UPDATE platform.sessions SET expires_at = now() - interval '1 minute'");

		assertThat(client.get("/api/v1/auth/me").status()).isEqualTo(401);
	}

	@Test
	@DisplayName("Phiên quá hạn tuyệt đối bị 401 dù vẫn dùng liên tục")
	void shouldRejectSessionWhenAbsoluteExpired() throws Exception {
		login(EMAIL, PASSWORD);
		TestPostgres.execute(
				"UPDATE platform.sessions SET expires_at = now() - interval '2 minutes', absolute_expires_at = now() - interval '1 minute'");

		assertThat(client.get("/api/v1/auth/me").status()).isEqualTo(401);
	}

	@Test
	@DisplayName("Tài khoản bị vô hiệu thì phiên đang có cũng mất hiệu lực")
	void shouldRejectExistingSessionWhenUserDisabled() throws Exception {
		login(EMAIL, PASSWORD);
		TestPostgres.execute("UPDATE platform.users SET status = 'DISABLED'");

		assertThat(client.get("/api/v1/auth/me").status()).isEqualTo(401);
	}

	@Test
	@DisplayName("Dùng phiên lâu hơn 5 phút thì gia hạn trượt thêm 30 ngày; dùng dồn dập thì không ghi DB")
	void shouldSlideExpiryOnlyWhenTouchIntervalPassed() throws Exception {
		login(EMAIL, PASSWORD);

		TestPostgres.execute("UPDATE platform.sessions SET last_seen_at = now() - interval '1 minute', expires_at = now() + interval '1 day'");
		client.get("/api/v1/auth/me");
		assertThat(TestPostgres.scalar("SELECT last_seen_at < now() - interval '30 seconds' FROM platform.sessions")).isEqualTo(true);
		assertThat(TestPostgres.scalar("SELECT expires_at < now() + interval '2 days' FROM platform.sessions")).isEqualTo(true);

		TestPostgres.execute("UPDATE platform.sessions SET last_seen_at = now() - interval '10 minutes', expires_at = now() + interval '1 day'");
		client.get("/api/v1/auth/me");
		assertThat(TestPostgres.scalar("SELECT last_seen_at > now() - interval '1 minute' FROM platform.sessions")).isEqualTo(true);
		assertThat(TestPostgres.scalar("SELECT expires_at > now() + interval '29 days' FROM platform.sessions")).isEqualTo(true);
		assertThat(TestPostgres.scalar("SELECT expires_at <= absolute_expires_at FROM platform.sessions")).isEqualTo(true);
	}

	@Test
	@DisplayName("Sau khi đăng nhập, đường dẫn không tồn tại trả 404 Problem Details, không lộ chi tiết nội bộ")
	void shouldReturn404ProblemWhenLoggedInAndPathUnknown() throws Exception {
		login(EMAIL, PASSWORD);

		Response response = client.get("/api/v1/khong-ton-tai");

		assertThat(response.status()).isEqualTo(404);
		assertThat(response.contentType()).contains("application/problem+json");
		assertThat(response.<String>json("$.code")).isEqualTo("RESOURCE_NOT_FOUND");
		assertThat(response.body()).doesNotContain("Exception").doesNotContain("at com.");
	}

	@Test
	@DisplayName("Endpoint actuator ngoài health không được mở ngay cả khi đã đăng nhập")
	void shouldNotExposeEnvEndpointEvenWhenLoggedIn() throws Exception {
		login(EMAIL, PASSWORD);

		assertThat(client.get("/actuator/env").status()).isEqualTo(404);
	}

	// ---------- Đổi mật khẩu (TASK-024) ----------

	@Test
	@DisplayName("Đổi mật khẩu: mật khẩu mới dùng được, cũ hết dùng, phiên khác bị thu hồi nhưng phiên hiện tại còn, có audit không lộ mật khẩu")
	void shouldChangePasswordAndRevokeOtherSessions() throws Exception {
		login(EMAIL, PASSWORD);
		TestHttpClient other = new TestHttpClient(port);
		other.get("/api/v1/auth/csrf");
		assertThat(other.post("/api/v1/auth/login", loginJson(EMAIL, PASSWORD)).status()).isEqualTo(200);

		Response changed = client.post("/api/v1/auth/change-password", "{\"currentPassword\":\"" + PASSWORD + "\",\"newPassword\":\"mat-khau-moi-456\"}");

		assertThat(changed.status()).isEqualTo(204);
		assertThat(client.get("/api/v1/auth/me").status()).isEqualTo(200);
		assertThat(other.get("/api/v1/auth/me").status()).isEqualTo(401);
		assertThat(login(EMAIL, PASSWORD).status()).isEqualTo(401);
		assertThat(login(EMAIL, "mat-khau-moi-456").status()).isEqualTo(200);
		assertThat(((Number) TestPostgres.scalar("SELECT count(*) FROM platform.audit_events WHERE action = 'user.password_changed'")).intValue()).isEqualTo(1);
		assertThat(((Number) TestPostgres.scalar("SELECT count(*) FROM platform.audit_events WHERE coalesce(old_value, '') || coalesce(new_value, '') LIKE '%mat-khau%'")).intValue())
				.isZero();
	}

	@Test
	@DisplayName("Đổi mật khẩu: sai mật khẩu hiện tại bị từ chối và tính vào bộ đếm sai; mật khẩu yếu hoặc trùng mật khẩu cũ bị từ chối; cần đăng nhập")
	void shouldRejectInvalidPasswordChange() throws Exception {
		client.get("/api/v1/auth/csrf");
		assertThat(client.post("/api/v1/auth/change-password", "{\"currentPassword\":\"" + PASSWORD + "\",\"newPassword\":\"mat-khau-moi-456\"}").status())
				.isEqualTo(401);

		login(EMAIL, PASSWORD);
		Response wrong = client.post("/api/v1/auth/change-password", "{\"currentPassword\":\"sai-sai-sai-1\",\"newPassword\":\"mat-khau-moi-456\"}");
		assertThat(wrong.status()).isEqualTo(400);
		assertThat(failedAttempts()).isEqualTo(1);
		assertThat(client.post("/api/v1/auth/change-password", "{\"currentPassword\":\"" + PASSWORD + "\",\"newPassword\":\"ngan\"}").status()).isEqualTo(400);
		assertThat(client.post("/api/v1/auth/change-password", "{\"currentPassword\":\"" + PASSWORD + "\",\"newPassword\":\"" + PASSWORD + "\"}").status()).isEqualTo(400);
		assertThat(client.post("/api/v1/auth/change-password", "{\"currentPassword\":\"" + PASSWORD + "\"}").status()).isEqualTo(400);
		assertThat(login(EMAIL, PASSWORD).status()).isEqualTo(200);
		assertThat(((Number) TestPostgres.scalar("SELECT count(*) FROM platform.audit_events WHERE action = 'user.password_changed'")).intValue()).isZero();
	}

	// ---------- hỗ trợ ----------

	private Response login(String identifier, String password) throws Exception {
		client.get("/api/v1/auth/csrf");
		return client.post("/api/v1/auth/login", loginJson(identifier, password));
	}

	private static String loginJson(String identifier, String password) {
		return "{\"identifier\":\"" + identifier + "\",\"password\":\"" + password + "\"}";
	}

	private static int sessionCount() throws SQLException {
		return ((Number) TestPostgres.scalar("SELECT count(*) FROM platform.sessions")).intValue();
	}

	private static int failedAttempts() throws SQLException {
		return ((Number) TestPostgres.scalar("SELECT failed_attempts FROM platform.credentials")).intValue();
	}

}
