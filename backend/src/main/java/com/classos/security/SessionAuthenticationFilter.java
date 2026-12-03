package com.classos.security;

import java.io.IOException;
import java.util.List;
import java.util.Optional;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import com.classos.platform.identity.AuthenticatedUser;
import com.classos.platform.identity.SessionService;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Đọc cookie phiên, tra {@code platform.sessions} và đặt người dùng vào SecurityContext.
 * Cookie thiếu hoặc sai thì request đi tiếp như ẩn danh và bị chặn bởi quy tắc từ chối mặc định.
 * Cố ý không khai báo là bean: nếu là bean, Spring Boot sẽ đăng ký thêm một lần ngoài filter chain của Spring Security.
 */
class SessionAuthenticationFilter extends OncePerRequestFilter {

	private final SessionService sessionService;
	private final String cookieName;

	SessionAuthenticationFilter(SessionService sessionService, String cookieName) {
		this.sessionService = sessionService;
		this.cookieName = cookieName;
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		Optional<AuthenticatedUser> user = sessionService.authenticate(readCookie(request));
		user.ifPresent(principal -> {
			SecurityContext context = SecurityContextHolder.getContextHolderStrategy().createEmptyContext();
			// Chưa có role/permission: thêm ở TASK-008. Hiện chỉ biết "đã xác thực".
			context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(principal, null, List.of()));
			SecurityContextHolder.getContextHolderStrategy().setContext(context);
		});
		chain.doFilter(request, response);
	}

	private String readCookie(HttpServletRequest request) {
		Cookie[] cookies = request.getCookies();
		if (cookies == null) {
			return null;
		}
		for (Cookie cookie : cookies) {
			if (cookieName.equals(cookie.getName())) {
				return cookie.getValue();
			}
		}
		return null;
	}

}
