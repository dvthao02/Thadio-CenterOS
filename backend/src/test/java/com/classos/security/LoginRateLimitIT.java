package com.classos.security;

import static org.assertj.core.api.Assertions.assertThat;


import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.test.context.TestPropertySource;

import com.classos.identity.account.UserService;
import com.classos.support.AbstractIntegrationTest;
import com.classos.support.TestHttpClient;
import com.classos.support.TestHttpClient.Response;
import com.classos.support.TestPostgres;

/** Giới hạn đăng nhập theo IP: vượt ngưỡng thì 429 {@code RATE_LIMITED} kèm Retry-After, và chỉ áp cho endpoint đăng nhập. */
@TestPropertySource(properties = "classos.security.login-rate-limit-per-minute=5")
class LoginRateLimitIT extends AbstractIntegrationTest {

	@Value("${local.server.port}")
	private int port;

	@Autowired
	private UserService userService;

	private TestHttpClient client;

	@BeforeEach
	void setUp() throws Exception {
		TestPostgres.clearIdentity();
		userService.createUser("gv@example.com", null, "Cô Hoa", "mat-khau-dung-123");
		client = new TestHttpClient(port);
		client.get("/api/v1/auth/csrf");
	}

	@Test
	@DisplayName("Quá 5 lần đăng nhập/phút từ một IP thì 429 RATE_LIMITED kèm Retry-After, kể cả khi mật khẩu đúng; endpoint khác không bị ảnh hưởng")
	void shouldRejectLoginAttemptsOverLimit() throws Exception {
		// Dò nhiều tài khoản khác nhau từ cùng một IP: khóa theo tài khoản không chặn được, giới hạn theo IP chặn.
		for (int i = 0; i < 5; i++) {
			Response response = client.post("/api/v1/auth/login", "{\"identifier\":\"nguoi" + i + "@example.com\",\"password\":\"sai-mat-khau-1\"}");
			assertThat(response.status()).isEqualTo(401);
		}

		Response limited = client.post("/api/v1/auth/login", "{\"identifier\":\"gv@example.com\",\"password\":\"mat-khau-dung-123\"}");

		assertThat(limited.status()).isEqualTo(429);
		assertThat(limited.<String>json("$.code")).isEqualTo("RATE_LIMITED");
		assertThat(limited.<String>json("$.traceId")).isNotBlank();
		assertThat(limited.headers().firstValue("Retry-After")).isPresent();
		assertThat(limited.setCookie("classos_session")).isNull();
		// Đổi mật khẩu bằng link cũng là đường công khai nên dùng chung giới hạn.
		assertThat(client.post("/api/v1/auth/password-link", "{\"token\":\"x\",\"newPassword\":\"mat-khau-moi-123\"}").status()).isEqualTo(429);
		assertThat(client.get("/api/v1/auth/csrf").status()).isEqualTo(204);
		assertThat(client.get("/api/v1/auth/me").status()).isEqualTo(401);
	}

}
