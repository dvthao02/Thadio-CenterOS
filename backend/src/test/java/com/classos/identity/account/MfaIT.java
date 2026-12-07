package com.classos.identity.account;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.SQLException;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.test.context.TestPropertySource;

import com.classos.support.AbstractIntegrationTest;
import com.classos.support.RbacFixtures;
import com.classos.support.TestHttpClient;
import com.classos.support.TestHttpClient.Response;
import com.classos.support.TestPostgres;

/** Xác thực hai lớp TOTP qua HTTP thật, với cấu hình bắt buộc MFA cho quản trị platform bật sẵn. */
@TestPropertySource(properties = "classos.security.require-platform-mfa=true")
class MfaIT extends AbstractIntegrationTest {

	private static final String EMAIL = "quan.tri@example.com";
	private static final String PASSWORD = "mat-khau-dung-123";

	@Value("${local.server.port}")
	private int port;

	@Autowired
	private UserService userService;

	private TestHttpClient client;
	private UUID userId;

	@BeforeEach
	void setUp() throws SQLException {
		TestPostgres.clearIdentity();
		userId = userService.createUser(EMAIL, null, "Quản trị", PASSWORD).getId();
		client = new TestHttpClient(port);
	}

	@Test
	@DisplayName("Chưa bật MFA: đăng nhập chỉ cần mật khẩu, không đổi hành vi cũ")
	void shouldLoginWithPasswordOnlyWhenMfaNotEnabled() throws Exception {
		assertThat(login(null).status()).isEqualTo(200);
		Response status = client.get("/api/v1/auth/mfa");
		assertThat(status.<Boolean>json("$.enabled")).isFalse();
	}

	@Test
	@DisplayName("Đăng ký → xác nhận trả 8 mã khôi phục; bí mật trong DB đã mã hóa, mã khôi phục chỉ lưu băm")
	void shouldEnrollAndConfirm() throws Exception {
		login(null);

		Response enroll = client.post("/api/v1/auth/mfa/enroll", "{}");
		assertThat(enroll.status()).isEqualTo(200);
		String secret = enroll.json("$.secret");
		assertThat(secret).matches("[A-Z2-7]{32}");
		assertThat(enroll.<String>json("$.otpauthUri")).startsWith("otpauth://totp/ClassOS%3A").contains("secret=" + secret);
		assertThat(enroll.<String>json("$.qrSvg")).startsWith("<svg");
		// Chưa xác nhận thì chưa có hiệu lực.
		assertThat(client.get("/api/v1/auth/mfa").<Boolean>json("$.enabled")).isFalse();

		Response confirm = client.post("/api/v1/auth/mfa/confirm", "{\"code\":\"" + currentCode(secret) + "\"}");
		assertThat(confirm.status()).isEqualTo(200);
		List<String> recovery = confirm.json("$.recoveryCodes");
		assertThat(recovery).hasSize(8).allMatch(code -> code.matches("[A-Z2-7]{5}-[A-Z2-7]{5}"));
		Response status = client.get("/api/v1/auth/mfa");
		assertThat(status.<Boolean>json("$.enabled")).isTrue();
		assertThat(status.<Integer>json("$.recoveryCodesLeft")).isEqualTo(8);

		String stored = (String) TestPostgres.scalar("SELECT secret_cipher FROM platform.user_mfa");
		assertThat(stored).doesNotContain(secret);
		Object plainRecoveryStored = TestPostgres.scalar(
				"SELECT count(*) FROM platform.user_mfa_recovery_codes WHERE code_hash = sha256(convert_to(?, 'UTF8'))", recovery.get(0).replace("-", ""));
		assertThat(((Number) plainRecoveryStored).intValue()).isEqualTo(1);
		assertThat(TestPostgres.scalar("SELECT count(*) FROM platform.audit_events WHERE action = 'user.mfa_enabled'")).isEqualTo(1L);
	}

	@Test
	@DisplayName("Xác nhận bằng mã sai bị từ chối và MFA vẫn chưa bật; enroll lại khi đã bật trả 409")
	void shouldRejectWrongConfirmAndDoubleEnroll() throws Exception {
		login(null);
		String secret = client.post("/api/v1/auth/mfa/enroll", "{}").json("$.secret");

		Response wrong = client.post("/api/v1/auth/mfa/confirm", "{\"code\":\"000000\"}");
		assertThat(wrong.status()).isEqualTo(401);
		assertThat(wrong.<String>json("$.code")).isEqualTo("INVALID_MFA_CODE");
		assertThat(client.get("/api/v1/auth/mfa").<Boolean>json("$.enabled")).isFalse();

		// Đăng ký lại khi chưa xác nhận: thay bí mật mới, bí mật cũ hết dùng được.
		String secret2 = client.post("/api/v1/auth/mfa/enroll", "{}").json("$.secret");
		assertThat(secret2).isNotEqualTo(secret);
		assertThat(client.post("/api/v1/auth/mfa/confirm", "{\"code\":\"" + currentCode(secret2) + "\"}").status()).isEqualTo(200);

		Response again = client.post("/api/v1/auth/mfa/enroll", "{}");
		assertThat(again.status()).isEqualTo(409);
		assertThat(client.post("/api/v1/auth/mfa/confirm", "{\"code\":\"" + currentCode(secret2) + "\"}").status()).isEqualTo(409);
	}

	@Test
	@DisplayName("Đã bật MFA: thiếu mã → 401 MFA_REQUIRED; mã sai → 401 INVALID_MFA_CODE; mã đúng → 200")
	void shouldRequireMfaCodeOnLoginOnceEnabled() throws Exception {
		String secret = enableMfa();
		client = new TestHttpClient(port);

		Response missing = login(null);
		assertThat(missing.status()).isEqualTo(401);
		assertThat(missing.<String>json("$.code")).isEqualTo("MFA_REQUIRED");
		assertThat(missing.setCookie("classos_session")).isNull();

		Response wrong = login("123456");
		assertThat(wrong.status()).isEqualTo(401);
		assertThat(wrong.<String>json("$.code")).isEqualTo("INVALID_MFA_CODE");
		assertThat(wrong.setCookie("classos_session")).isNull();

		// Mã của bước kế tiếp (nằm trong cửa sổ ±1); mã dùng khi xác nhận đã bị ghi nhận là đã dùng.
		Response ok = login(codeAtOffset(secret, 1));
		assertThat(ok.status()).isEqualTo(200);
		assertThat(ok.setCookie("classos_session")).isNotNull();
	}

	@Test
	@DisplayName("Mã TOTP chỉ dùng một lần: dùng lại cùng mã (replay) bị từ chối, kể cả mã đã dùng khi xác nhận")
	void shouldRejectReplayedTotpCode() throws Exception {
		String secret = enableMfa();
		String confirmCode = currentCode(secret);
		client = new TestHttpClient(port);

		// Mã đã dùng khi xác nhận (bước hiện tại hoặc bước trước đó) không dùng lại được.
		assertThat(login(confirmCode).status()).isEqualTo(401);

		String next = codeAtOffset(secret, 1);
		assertThat(login(next).status()).isEqualTo(200);
		Response replay = login(next);
		assertThat(replay.status()).isEqualTo(401);
		assertThat(replay.<String>json("$.code")).isEqualTo("INVALID_MFA_CODE");
	}

	@Test
	@DisplayName("Mã khôi phục dùng được đúng một lần, chấp nhận viết thường/không gạch nối")
	void shouldAcceptRecoveryCodeOnce() throws Exception {
		List<String> recovery = enableMfaReturningRecoveryCodes();
		client = new TestHttpClient(port);

		assertThat(login(recovery.get(0).toLowerCase().replace("-", "")).status()).isEqualTo(200);
		Response reused = login(recovery.get(0));
		assertThat(reused.status()).isEqualTo(401);
		assertThat(reused.<String>json("$.code")).isEqualTo("INVALID_MFA_CODE");
		assertThat(login(recovery.get(1)).status()).isEqualTo(200);
		assertThat(client.get("/api/v1/auth/mfa").<Integer>json("$.recoveryCodesLeft")).isEqualTo(6);
	}

	@Test
	@DisplayName("Nhập sai mã MFA 5 lần thì khóa tài khoản: mã đúng cũng bị từ chối")
	void shouldLockAccountAfterRepeatedWrongMfaCodes() throws Exception {
		String secret = enableMfa();
		client = new TestHttpClient(port);

		for (int i = 0; i < 5; i++) {
			assertThat(login("00000" + i).status()).isEqualTo(401);
		}

		Response locked = login(codeAtOffset(secret, 1));
		assertThat(locked.status()).isEqualTo(401);
		assertThat(locked.<String>json("$.code")).isEqualTo("INVALID_CREDENTIALS");
	}

	@Test
	@DisplayName("Quản trị platform chưa bật MFA bị chặn 403 MFA_ENROLLMENT_REQUIRED; bật rồi thì dùng được; người không có quyền vẫn chỉ thấy ACCESS_DENIED")
	void shouldBlockPlatformApiUntilMfaEnabled() throws Exception {
		RbacFixtures.grantPlatformAdmin(userId);
		login(null);

		Response blocked = client.get("/api/v1/platform/tenants");
		assertThat(blocked.status()).isEqualTo(403);
		assertThat(blocked.<String>json("$.code")).isEqualTo("MFA_ENROLLMENT_REQUIRED");

		String secret = client.post("/api/v1/auth/mfa/enroll", "{}").json("$.secret");
		client.post("/api/v1/auth/mfa/confirm", "{\"code\":\"" + currentCode(secret) + "\"}");
		assertThat(client.get("/api/v1/platform/tenants").status()).isEqualTo(200);

		// Người dùng thường (không có quyền platform): không lộ thông tin về MFA.
		userService.createUser("thuong@example.com", null, "Thường", PASSWORD);
		TestHttpClient other = new TestHttpClient(port);
		other.get("/api/v1/auth/csrf");
		other.post("/api/v1/auth/login", "{\"identifier\":\"thuong@example.com\",\"password\":\"" + PASSWORD + "\"}");
		Response denied = other.get("/api/v1/platform/tenants");
		assertThat(denied.status()).isEqualTo(403);
		assertThat(denied.<String>json("$.code")).isEqualTo("ACCESS_DENIED");
	}

	@Test
	@DisplayName("Tắt MFA cần cả mật khẩu và mã hợp lệ; sai thì giữ nguyên, đúng thì xóa bí mật và mã khôi phục")
	void shouldDisableMfaOnlyWithPasswordAndCode() throws Exception {
		String secret = enableMfa();

		Response wrongPassword = client.post("/api/v1/auth/mfa/disable", "{\"password\":\"sai-mat-khau-1\",\"code\":\"" + codeAtOffset(secret, 1) + "\"}");
		assertThat(wrongPassword.status()).isEqualTo(400);
		Response wrongCode = client.post("/api/v1/auth/mfa/disable", "{\"password\":\"" + PASSWORD + "\",\"code\":\"000000\"}");
		assertThat(wrongCode.status()).isEqualTo(401);
		assertThat(wrongCode.<String>json("$.code")).isEqualTo("INVALID_MFA_CODE");
		assertThat(client.get("/api/v1/auth/mfa").<Boolean>json("$.enabled")).isTrue();

		Response ok = client.post("/api/v1/auth/mfa/disable", "{\"password\":\"" + PASSWORD + "\",\"code\":\"" + codeAtOffset(secret, 1) + "\"}");
		assertThat(ok.status()).isEqualTo(204);
		assertThat(client.get("/api/v1/auth/mfa").<Boolean>json("$.enabled")).isFalse();
		assertThat(TestPostgres.scalar("SELECT count(*) FROM platform.user_mfa")).isEqualTo(0L);
		assertThat(TestPostgres.scalar("SELECT count(*) FROM platform.user_mfa_recovery_codes")).isEqualTo(0L);
		assertThat(TestPostgres.scalar("SELECT count(*) FROM platform.audit_events WHERE action = 'user.mfa_disabled'")).isEqualTo(1L);
	}

	@Test
	@DisplayName("Các endpoint MFA yêu cầu đăng nhập")
	void shouldRequireLoginForMfaEndpoints() throws Exception {
		client.get("/api/v1/auth/csrf");

		assertThat(client.get("/api/v1/auth/mfa").status()).isEqualTo(401);
		assertThat(client.post("/api/v1/auth/mfa/enroll", "{}").status()).isEqualTo(401);
	}

	// ---------- hỗ trợ ----------

	private Response login(String mfaCode) throws Exception {
		client.get("/api/v1/auth/csrf");
		String mfa = mfaCode == null ? "" : ",\"mfaCode\":\"" + mfaCode + "\"";
		return client.post("/api/v1/auth/login", "{\"identifier\":\"" + EMAIL + "\",\"password\":\"" + PASSWORD + "\"" + mfa + "}");
	}

	private String enableMfa() throws Exception {
		login(null);
		String secret = client.post("/api/v1/auth/mfa/enroll", "{}").json("$.secret");
		assertThat(client.post("/api/v1/auth/mfa/confirm", "{\"code\":\"" + currentCode(secret) + "\"}").status()).isEqualTo(200);
		return secret;
	}

	private List<String> enableMfaReturningRecoveryCodes() throws Exception {
		login(null);
		String secret = client.post("/api/v1/auth/mfa/enroll", "{}").json("$.secret");
		return client.post("/api/v1/auth/mfa/confirm", "{\"code\":\"" + currentCode(secret) + "\"}").json("$.recoveryCodes");
	}

	private static String currentCode(String secret) {
		return codeAtOffset(secret, 0);
	}

	private static String codeAtOffset(String secret, int stepOffset) {
		return Totp.codeAt(secret, Totp.stepAt(System.currentTimeMillis() / 1000) + stepOffset);
	}

}
