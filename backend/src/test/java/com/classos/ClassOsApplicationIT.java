package com.classos;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;

import com.classos.support.AbstractIntegrationTest;

class ClassOsApplicationIT extends AbstractIntegrationTest {

	@Value("${local.server.port}")
	private int port;

	@Test
	@DisplayName("Ứng dụng khởi động, kết nối được database và endpoint health báo UP")
	void shouldReportUpWhenHealthEndpointIsCalled() throws Exception {
		HttpResponse<String> response = get("/actuator/health");

		assertThat(response.statusCode()).isEqualTo(200);
		assertThat(response.body()).contains("\"status\":\"UP\"");
		assertThat(response.headers().firstValue("X-Trace-Id")).isPresent();
	}

	@Test
	@DisplayName("Endpoint quản trị khác không truy cập được khi chưa đăng nhập")
	void shouldRejectEnvEndpointWhenNotLoggedIn() throws Exception {
		HttpResponse<String> response = get("/actuator/env");

		assertThat(response.statusCode()).isEqualTo(401);
	}

	@Test
	@DisplayName("Đường dẫn bất kỳ khi chưa đăng nhập trả 401 Problem Details, không lộ đường dẫn có tồn tại hay không")
	void shouldReturnUnauthenticatedProblemWhenPathIsUnknownAndNotLoggedIn() throws Exception {
		HttpResponse<String> response = get("/api/v1/khong-ton-tai");

		assertThat(response.statusCode()).isEqualTo(401);
		assertThat(response.headers().firstValue("Content-Type").orElse("")).contains("application/problem+json");
		assertThat(response.body()).contains("\"code\":\"UNAUTHENTICATED\"").contains("\"traceId\":\"");
		assertThat(response.body()).doesNotContain("Exception").doesNotContain("at com.");
	}

	private HttpResponse<String> get(String path) throws Exception {
		HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).GET().build();
		return HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());
	}

}
