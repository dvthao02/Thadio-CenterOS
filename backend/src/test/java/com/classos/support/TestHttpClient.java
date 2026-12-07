package com.classos.support;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.jayway.jsonpath.JsonPath;

/**
 * Client HTTP thật (JDK) cho test tích hợp, giữ cookie như trình duyệt và tự gửi header CSRF khi đã có cookie XSRF-TOKEN.
 * Cố ý không dùng MockMvc để kiểm tra đúng header Set-Cookie và luồng thật qua filter chain.
 */
public final class TestHttpClient {

	public record Response(int status, String body, java.net.http.HttpHeaders headers) {

		public List<String> setCookies() {
			return headers.allValues("Set-Cookie");
		}

		/** Header Set-Cookie của cookie có tên này, hoặc null. */
		public String setCookie(String name) {
			return setCookies().stream().filter(value -> value.startsWith(name + "=")).findFirst().orElse(null);
		}

		public <T> T json(String path) {
			return JsonPath.read(body, path);
		}

		public String contentType() {
			return headers.firstValue("Content-Type").orElse("");
		}

	}

	private final int port;
	private final HttpClient http = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER).build();
	private final Map<String, String> cookies = new LinkedHashMap<>();

	public TestHttpClient(int port) {
		this.port = port;
	}

	public Response get(String path) throws Exception {
		return send(builder(path).GET().build());
	}

	/** GET kèm header tùy ý (để thử giả mạo header tenant/role). */
	public Response getWithHeaders(String path, String... namesAndValues) throws Exception {
		HttpRequest.Builder builder = builder(path);
		for (int i = 0; i < namesAndValues.length; i += 2) {
			builder.header(namesAndValues[i], namesAndValues[i + 1]);
		}
		return send(builder.GET().build());
	}

	/** POST JSON, tự gửi X-XSRF-TOKEN nếu đang có cookie XSRF-TOKEN (như một SPA đúng cách). */
	public Response post(String path, String jsonBody) throws Exception {
		HttpRequest.Builder builder = builder(path);
		String csrf = cookies.get("XSRF-TOKEN");
		if (csrf != null) {
			builder.header("X-XSRF-TOKEN", csrf);
		}
		return send(builder.POST(HttpRequest.BodyPublishers.ofString(jsonBody)).build());
	}

	/** POST nội dung thô (ví dụ tệp CSV) với Content-Type tự chọn, vẫn tự gửi X-XSRF-TOKEN như {@link #post}. */
	public Response postRaw(String path, byte[] body, String contentType) throws Exception {
		HttpRequest.Builder builder = builder(path).setHeader("Content-Type", contentType);
		String csrf = cookies.get("XSRF-TOKEN");
		if (csrf != null) {
			builder.header("X-XSRF-TOKEN", csrf);
		}
		return send(builder.POST(HttpRequest.BodyPublishers.ofByteArray(body)).build());
	}

	/** POST JSON kèm thêm một header tùy ý (ví dụ Idempotency-Key), vẫn tự gửi X-XSRF-TOKEN như {@link #post}. */
	public Response postWithHeader(String path, String jsonBody, String name, String value) throws Exception {
		HttpRequest.Builder builder = builder(path).header(name, value);
		String csrf = cookies.get("XSRF-TOKEN");
		if (csrf != null) {
			builder.header("X-XSRF-TOKEN", csrf);
		}
		return send(builder.POST(HttpRequest.BodyPublishers.ofString(jsonBody)).build());
	}

	/** PUT JSON, tự gửi X-XSRF-TOKEN như {@link #post}. */
	public Response put(String path, String jsonBody) throws Exception {
		HttpRequest.Builder builder = builder(path);
		String csrf = cookies.get("XSRF-TOKEN");
		if (csrf != null) {
			builder.header("X-XSRF-TOKEN", csrf);
		}
		return send(builder.PUT(HttpRequest.BodyPublishers.ofString(jsonBody)).build());
	}

	/** PATCH JSON, tự gửi X-XSRF-TOKEN như {@link #post}. */
	public Response patch(String path, String jsonBody) throws Exception {
		HttpRequest.Builder builder = builder(path);
		String csrf = cookies.get("XSRF-TOKEN");
		if (csrf != null) {
			builder.header("X-XSRF-TOKEN", csrf);
		}
		return send(builder.method("PATCH", HttpRequest.BodyPublishers.ofString(jsonBody)).build());
	}

	/** POST JSON với header CSRF do test tự chọn (để thử giá trị sai). */
	public Response postWithCsrfHeader(String path, String jsonBody, String csrfHeader) throws Exception {
		return send(builder(path).header("X-XSRF-TOKEN", csrfHeader).POST(HttpRequest.BodyPublishers.ofString(jsonBody)).build());
	}

	/** POST JSON cố ý không kèm header CSRF. */
	public Response postWithoutCsrf(String path, String jsonBody) throws Exception {
		return send(builder(path).POST(HttpRequest.BodyPublishers.ofString(jsonBody)).build());
	}

	public String cookie(String name) {
		return cookies.get(name);
	}

	public void setCookie(String name, String value) {
		cookies.put(name, value);
	}

	public void clearCookies() {
		cookies.clear();
	}

	private HttpRequest.Builder builder(String path) {
		HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
				.header("Content-Type", "application/json");
		if (!cookies.isEmpty()) {
			List<String> pairs = new ArrayList<>();
			cookies.forEach((name, value) -> pairs.add(name + "=" + value));
			builder.header("Cookie", String.join("; ", pairs));
		}
		return builder;
	}

	private Response send(HttpRequest request) throws Exception {
		HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
		for (String header : response.headers().allValues("Set-Cookie")) {
			String pair = header.substring(0, header.indexOf(';') < 0 ? header.length() : header.indexOf(';'));
			int eq = pair.indexOf('=');
			String name = pair.substring(0, eq);
			String value = pair.substring(eq + 1);
			boolean expired = value.isEmpty() || header.toLowerCase().contains("max-age=0");
			if (expired) {
				cookies.remove(name);
			}
			else {
				cookies.put(name, value);
			}
		}
		return new Response(response.statusCode(), response.body(), response.headers());
	}

}
