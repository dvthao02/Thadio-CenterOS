package com.classos.platform.diagnostics;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;

import com.classos.common.web.TraceIdFilter;
import com.classos.identity.account.UserService;
import com.classos.support.AbstractIntegrationTest;
import com.classos.support.RbacFixtures;
import com.classos.support.TestHttpClient;
import com.classos.support.TestHttpClient.Response;
import com.classos.support.TestPostgres;

/** Theo dõi lỗi: log ERROR được lưu và gom nhóm, tra được bằng mã hỗ trợ, chỉ quản trị đọc được, trình duyệt báo lỗi được. */
class ErrorTrackingIT extends AbstractIntegrationTest {

	private static final String PASSWORD = "mat-khau-dung-123";
	private static final String URL = "/api/v1/platform/errors";
	private static final String TRACE = "abcdefabcdefabcdefabcdefabcdef12";
	// Tên logger riêng để chỉ nhìn đúng lỗi của test này, không lẫn lỗi do test khác sinh ra.
	private static final Logger probe = LoggerFactory.getLogger("com.classos.ErrorTrackingProbe");

	@Value("${local.server.port}")
	private int port;

	@Autowired
	private UserService userService;

	private TestHttpClient admin;

	@BeforeEach
	void setUp() throws Exception {
		TestPostgres.clearIdentity();
		TestPostgres.execute("DELETE FROM platform.error_events");
		UUID adminId = userService.createUser("admin@example.com", null, "Quản trị", PASSWORD).getId();
		RbacFixtures.grantPlatformAdmin(adminId);
		userService.createUser("thuong@example.com", null, "Người thường", PASSWORD);
		admin = loggedIn("admin@example.com");
	}

	@Test
	@DisplayName("Log ERROR được gom nhóm, đếm số lần, che dữ liệu nhạy cảm và tìm được bằng mã hỗ trợ; sửa rồi tái diễn thì mở lại")
	void shouldTrackLoggedError() throws Exception {
		fail("khong-lien-quan", "hong mat khau password=BiMat123 cua an@example.com");
		fail(TRACE, "hong lan hai");
		waitFor(() -> scalar("SELECT occurrences FROM platform.error_events") == 2);

		Response list = admin.get(URL + "?q=" + TRACE);
		assertThat(list.status()).isEqualTo(200);
		assertThat(list.<Integer>json("$.totalItems")).isEqualTo(1);
		assertThat(list.<String>json("$.items[0].source")).isEqualTo("API");
		assertThat(list.<String>json("$.items[0].errorType")).isEqualTo("java.lang.IllegalStateException");
		assertThat(list.<String>json("$.items[0].location")).contains("ErrorTrackingIT.fail(ErrorTrackingIT.java:");
		String id = list.json("$.items[0].id");

		Response detail = admin.get(URL + "/" + id);
		assertThat(detail.<List<String>>json("$.recent[*].traceId")).containsExactly(TRACE, "khong-lien-quan");
		assertThat(detail.body()).doesNotContain("BiMat123", "an@example.com");
		assertThat(detail.<String>json("$.stackTrace")).contains("IllegalStateException");

		Response resolved = admin.post(URL + "/" + id + "/status", "{\"status\":\"RESOLVED\"}");
		assertThat(resolved.<String>json("$.item.status")).isEqualTo("RESOLVED");
		assertThat(resolved.<String>json("$.statusChangedByName")).isEqualTo("Quản trị");
		fail(TRACE, "hong lai");
		waitFor(() -> scalar("SELECT count(*) FROM platform.error_events WHERE status = 'OPEN' AND occurrences = 3") == 1);
	}

	@Test
	@DisplayName("Người đã đăng nhập báo lỗi giao diện được; đường dẫn bị cắt query; chỉ quản trị đọc; ẩn danh bị chặn")
	void shouldAcceptBrowserErrorsButProtectReading() throws Exception {
		TestHttpClient user = loggedIn("thuong@example.com");
		Response reported = user.post("/api/v1/client-errors",
				"{\"type\":\"TypeError\",\"message\":\"x is undefined\",\"stack\":\"at render (page.js:1:2)\",\"path\":\"/manage/students?q=Nguyen\"}");
		assertThat(reported.status()).isEqualTo(204);
		waitFor(() -> scalar("SELECT count(*) FROM platform.error_events WHERE source = 'WEB'") == 1);
		assertThat((String) TestPostgres.scalar("SELECT request_path FROM platform.error_occurrences WHERE user_id IS NOT NULL"))
				.isEqualTo("/manage/students");

		assertThat(user.get(URL).status()).isEqualTo(403);
		assertThat(user.post(URL + "/" + UUID.randomUUID() + "/status", "{\"status\":\"IGNORED\"}").status()).isEqualTo(403);
		assertThat(new TestHttpClient(port).get(URL).status()).isEqualTo(401);
		assertThat(user.post("/api/v1/client-errors", "{\"message\":\"\"}").status()).isEqualTo(400);
		assertThat(admin.get(URL + "/" + UUID.randomUUID()).status()).isEqualTo(404);
		assertThat(admin.get(URL + "?source=WEB&status=OPEN").<Integer>json("$.totalItems")).isEqualTo(1);
		assertThat(admin.get(URL + "?size=1000").status()).isEqualTo(400);
	}

	@Test
	@DisplayName("Tình trạng hệ thống có số liệu máy chủ, request, pool và số lỗi đang mở")
	void shouldExposeMonitoringNumbers() throws Exception {
		Response health = admin.get("/api/v1/platform/system/health");

		assertThat(health.status()).isEqualTo(200);
		assertThat(health.<String>json("$.server.appVersion")).isNotBlank();
		assertThat(health.<Number>json("$.server.memoryMaxBytes").longValue()).isPositive();
		assertThat(health.<Number>json("$.requests.total").longValue()).isPositive();
		assertThat(health.<List<String>>json("$.pools[*].name")).contains("classos-platform", "classos-tenant");
		assertThat(health.<Integer>json("$.openErrors")).isNotNull();
	}

	private static void fail(String traceId, String message) {
		MDC.put(TraceIdFilter.MDC_KEY, traceId);
		try {
			probe.error("Thao tác thử bị lỗi", new IllegalStateException(message));
		}
		finally {
			MDC.remove(TraceIdFilter.MDC_KEY);
		}
	}

	private static long scalar(String sql) {
		try {
			Object value = TestPostgres.scalar(sql);
			return value == null ? 0 : ((Number) value).longValue();
		}
		catch (java.sql.SQLException ex) {
			throw new IllegalStateException(ex);
		}
	}

	/** Lỗi được ghi trên luồng riêng nên phải chờ. */
	private static void waitFor(Supplier<Boolean> condition) throws InterruptedException {
		for (int i = 0; i < 100; i++) {
			if (condition.get()) {
				return;
			}
			Thread.sleep(50);
		}
		assertThat(condition.get()).as("lỗi đã được ghi").isTrue();
	}

	private TestHttpClient loggedIn(String email) throws Exception {
		TestHttpClient client = new TestHttpClient(port);
		client.get("/api/v1/auth/csrf");
		assertThat(client.post("/api/v1/auth/login", "{\"identifier\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}").status())
				.isEqualTo(200);
		return client;
	}

}
