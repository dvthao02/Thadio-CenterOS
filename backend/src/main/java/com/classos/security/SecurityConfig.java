package com.classos.security;

import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.authentication.session.NullAuthenticatedSessionStrategy;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;

import com.classos.identity.account.AuthProperties;
import com.classos.identity.account.SessionService;

/**
 * Chuỗi bảo mật duy nhất của ứng dụng (ADR-009, ADR-013). Mặc định từ chối: chỉ health, lấy CSRF, đăng nhập,
 * dùng link đặt mật khẩu và gửi đăng ký dùng thử được mở công khai; mọi đường dẫn khác cần phiên hợp lệ. Không dựa vào việc ẩn nút ở frontend.
 */
@Configuration(proxyBeanMethods = false)
@EnableWebSecurity
@Profile("!migrate-platform")
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
class SecurityConfig {

	@Bean
	SecurityFilterChain securityFilterChain(HttpSecurity http, SessionService sessionService,
			AuthProperties properties, ProblemSecurityHandler problemHandler) throws Exception {
		CookieCsrfTokenRepository csrfRepository = CookieCsrfTokenRepository.withHttpOnlyFalse();
		csrfRepository.setCookieCustomizer(cookie -> cookie
				.secure(properties.cookieSecure())
				.sameSite("Lax")
				.path("/"));

		http
				// Cookie CSRF cho SPA cùng origin; header X-XSRF-TOKEN mang giá trị thô của cookie.
				.csrf(csrf -> csrf
						.csrfTokenRepository(csrfRepository)
						.csrfTokenRequestHandler(new CsrfTokenRequestAttributeHandler())
						// Không xóa cookie CSRF mỗi khi một request được xác thực bởi SessionAuthenticationFilter: mặc định
						// Spring coi đó là "vừa đăng nhập" và xóa cookie, buộc client gọi lại /auth/csrf trước mỗi lần ghi.
						// (Có test hồi quy: AuthIT.shouldKeepCsrfCookieAcrossAuthenticatedRequests.)
						.sessionAuthenticationStrategy(new NullAuthenticatedSessionStrategy()))
				// Phiên do SessionAuthenticationFilter + bảng platform.sessions quản lý, Spring không tạo HttpSession.
				.sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
				.httpBasic(AbstractHttpConfigurer::disable)
				.formLogin(AbstractHttpConfigurer::disable)
				.logout(AbstractHttpConfigurer::disable)
				.requestCache(AbstractHttpConfigurer::disable)
				.authorizeHttpRequests(authorize -> authorize
						.requestMatchers("/actuator/health", "/actuator/health/**").permitAll()
						.requestMatchers(HttpMethod.GET, "/api/v1/auth/csrf").permitAll()
						.requestMatchers(HttpMethod.POST, "/api/v1/auth/login", "/api/v1/auth/password-link",
								"/api/v1/auth/registration-requests").permitAll()
						.anyRequest().authenticated())
				.exceptionHandling(handling -> handling
						.authenticationEntryPoint(problemHandler)
						.accessDeniedHandler(problemHandler))
				.addFilterBefore(new SessionAuthenticationFilter(sessionService, properties.cookieName()),
						UsernamePasswordAuthenticationFilter.class);
		return http.build();
	}

}
