package com.classos.security;

import java.io.IOException;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Profile;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerExceptionResolver;

import com.classos.common.error.ApiException;
import com.classos.common.error.ErrorCode;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Lỗi 401/403 sinh ra trong filter chain của Spring Security đi qua cùng {@code GlobalExceptionHandler}
 * để có cùng dạng Problem Details, mã {@code code} ổn định và {@code traceId} như mọi lỗi khác.
 */
@Component
@Profile("!migrate-platform")
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
class ProblemSecurityHandler implements AuthenticationEntryPoint, AccessDeniedHandler {

	private final HandlerExceptionResolver resolver;

	ProblemSecurityHandler(@Qualifier("handlerExceptionResolver") HandlerExceptionResolver resolver) {
		this.resolver = resolver;
	}

	@Override
	public void commence(HttpServletRequest request, HttpServletResponse response,
			AuthenticationException authException) throws IOException {
		resolver.resolveException(request, response, null,
				new ApiException(ErrorCode.UNAUTHENTICATED, "Vui lòng đăng nhập."));
	}

	@Override
	public void handle(HttpServletRequest request, HttpServletResponse response,
			AccessDeniedException accessDeniedException) throws IOException {
		if (accessDeniedException instanceof CsrfException) {
			resolver.resolveException(request, response, null,
					new ApiException(ErrorCode.CSRF_REJECTED, "Thiếu hoặc sai mã CSRF."));
		}
		else {
			resolver.resolveException(request, response, null,
					new ApiException(ErrorCode.ACCESS_DENIED, "Bạn không có quyền thực hiện thao tác này."));
		}
	}

}
