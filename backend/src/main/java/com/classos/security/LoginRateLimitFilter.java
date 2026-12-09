package com.classos.security;

import java.io.IOException;
import java.time.Clock;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Profile;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerExceptionResolver;

import com.classos.common.error.ApiException;
import com.classos.common.error.ErrorCode;
import com.classos.identity.account.AuthProperties;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Giới hạn số lần gọi đăng nhập theo địa chỉ IP (cửa sổ 1 phút) để chặn dò mật khẩu/mã MFA trên NHIỀU tài khoản — khóa tạm theo tài khoản
 * ({@code maxFailedLogins}) chỉ chặn dò MỘT tài khoản. Bộ đếm nằm trong bộ nhớ của tiến trình: đủ cho một máy chủ API; chạy nhiều bản thì mỗi bản
 * đếm riêng (giới hạn thực tế = n × ngưỡng) và nên bổ sung giới hạn ở reverse proxy. {@code loginRateLimitPerMinute = 0} là tắt.
 * Chỉ tin header {@code X-Forwarded-For} khi {@code trustForwardedFor = true} (chỉ bật khi API nằm sau reverse proxy của mình, vì client tự gửi header này được).
 */
@Component
@Profile("!migrate-platform")
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
class LoginRateLimitFilter extends OncePerRequestFilter {

	private static final long WINDOW_MILLIS = 60_000L;
	private static final int MAX_TRACKED_CLIENTS = 10_000;
	private static final Set<String> LIMITED_PATHS = Set.of("/api/v1/auth/login", "/api/v1/auth/password-link",
			"/api/v1/auth/registration-requests");

	private record Window(long startedAt, int count) {
	}

	private final Map<String, Window> windows = new ConcurrentHashMap<>();
	private final AuthProperties properties;
	private final Clock clock;
	private final HandlerExceptionResolver resolver;

	LoginRateLimitFilter(AuthProperties properties, Clock clock, @Qualifier("handlerExceptionResolver") HandlerExceptionResolver resolver) {
		this.properties = properties;
		this.clock = clock;
		this.resolver = resolver;
	}

	@Override
	protected boolean shouldNotFilter(HttpServletRequest request) {
		return properties.loginRateLimitPerMinute() <= 0 || !"POST".equals(request.getMethod()) || !LIMITED_PATHS.contains(request.getRequestURI());
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain) throws ServletException, IOException {
		long now = clock.millis();
		String client = clientAddress(request);
		if (windows.size() > MAX_TRACKED_CLIENTS) {
			windows.entrySet().removeIf(entry -> now - entry.getValue().startedAt() >= WINDOW_MILLIS);
		}
		Window window = windows.merge(client, new Window(now, 1),
				(old, fresh) -> now - old.startedAt() >= WINDOW_MILLIS ? fresh : new Window(old.startedAt(), old.count() + 1));
		if (window.count() > properties.loginRateLimitPerMinute()) {
			long retryAfter = Math.max(1, (WINDOW_MILLIS - (now - window.startedAt()) + 999) / 1000);
			response.setHeader("Retry-After", Long.toString(retryAfter));
			resolver.resolveException(request, response, null, new ApiException(ErrorCode.RATE_LIMITED, "Quá nhiều lần thử. Hãy thử lại sau ít phút."));
			return;
		}
		chain.doFilter(request, response);
	}

	private String clientAddress(HttpServletRequest request) {
		if (properties.trustForwardedFor()) {
			String forwarded = request.getHeader("X-Forwarded-For");
			if (forwarded != null && !forwarded.isBlank()) {
				// Proxy của mình thêm địa chỉ thật ở CUỐI danh sách; phần đầu do client tự khai nên không tin.
				String[] parts = forwarded.split(",");
				return parts[parts.length - 1].trim();
			}
		}
		return request.getRemoteAddr();
	}

}
