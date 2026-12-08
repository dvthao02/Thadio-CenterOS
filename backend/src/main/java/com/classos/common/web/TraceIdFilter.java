package com.classos.common.web;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Bao ngoài mọi request: gán mã truy vết (log và header {@code X-Trace-Id}), đưa phương thức, đường dẫn, tổ chức vào ngữ cảnh log,
 * ghi một dòng log cho mỗi lời gọi API và đón lỗi lọt qua mọi lớp xử lý phía trong.
 * Mã truy vết luôn tự sinh, không tin giá trị client gửi lên để tránh giả mạo hoặc chèn nội dung vào log.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class TraceIdFilter extends OncePerRequestFilter {

	public static final String MDC_KEY = "traceId";
	public static final String MDC_USER = "userId";
	public static final String MDC_TENANT = "tenantId";
	public static final String MDC_METHOD = "requestMethod";
	public static final String MDC_PATH = "requestPath";
	public static final String HEADER = "X-Trace-Id";

	private static final Logger log = LoggerFactory.getLogger(TraceIdFilter.class);
	private static final Pattern TENANT_PATH = Pattern.compile("^/api/v1/(?:tenants|platform/tenants)/([0-9a-fA-F-]{36})(?:/.*)?$");
	private static final int MAX_PATH = 300;

	// Không bắt buộc: test MockMvc standalone dựng filter mà không có Spring.
	private RequestMetrics metrics;

	@Autowired(required = false)
	void setMetrics(RequestMetrics metrics) {
		this.metrics = metrics;
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		String traceId = UUID.randomUUID().toString().replace("-", "");
		// Chỉ đường dẫn, không gồm query: từ khóa tìm kiếm có thể là tên hay số điện thoại.
		String path = request.getRequestURI();
		if (path.length() > MAX_PATH) {
			path = path.substring(0, MAX_PATH);
		}
		MDC.put(MDC_KEY, traceId);
		MDC.put(MDC_METHOD, request.getMethod());
		MDC.put(MDC_PATH, path);
		Matcher tenant = TENANT_PATH.matcher(path);
		if (tenant.matches()) {
			MDC.put(MDC_TENANT, tenant.group(1));
		}
		response.setHeader(HEADER, traceId);
		long started = System.nanoTime();
		boolean failed = false;
		try {
			chain.doFilter(request, response);
		}
		catch (RuntimeException | ServletException ex) {
			failed = true;
			log.error("Lỗi lọt qua lớp xử lý request", ex);
			if (response.isCommitted()) {
				throw ex;
			}
			writeInternalError(response, traceId);
		}
		finally {
			if (path.startsWith("/api/")) {
				report(request.getMethod(), path, failed ? 500 : response.getStatus(), (System.nanoTime() - started) / 1_000_000);
			}
			MDC.remove(MDC_KEY);
			MDC.remove(MDC_USER);
			MDC.remove(MDC_TENANT);
			MDC.remove(MDC_METHOD);
			MDC.remove(MDC_PATH);
		}
	}

	private void report(String method, String path, int status, long millis) {
		if (metrics != null) {
			metrics.record(status, millis);
		}
		if (status >= 500 || millis >= RequestMetrics.SLOW_MILLIS) {
			log.warn("{} {} -> {} ({} ms)", method, path, status, millis);
		}
		else {
			log.info("{} {} -> {} ({} ms)", method, path, status, millis);
		}
	}

	private static void writeInternalError(HttpServletResponse response, String traceId) throws IOException {
		response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
		response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
		response.setCharacterEncoding(StandardCharsets.UTF_8.name());
		response.getWriter().write("{\"status\":500,\"code\":\"INTERNAL_ERROR\",\"title\":\"Đã xảy ra lỗi hệ thống\",\"traceId\":\"" + traceId + "\"}");
	}

}
