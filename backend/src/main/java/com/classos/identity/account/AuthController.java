package com.classos.identity.account;

import java.time.Duration;

import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.classos.common.auth.AuthenticatedUser;
import com.classos.identity.account.AuthProperties;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/auth")
@Profile("!migrate-platform")
class AuthController {

	private final AuthService authService;
	private final UserService userService;
	private final UserConverter userConverter;
	private final AuthProperties properties;
	private final PasswordLinkService passwordLinkService;

	AuthController(AuthService authService, UserService userService, UserConverter userConverter,
			AuthProperties properties, PasswordLinkService passwordLinkService) {
		this.authService = authService;
		this.userService = userService;
		this.userConverter = userConverter;
		this.properties = properties;
		this.passwordLinkService = passwordLinkService;
	}

	/**
	 * Cấp cookie CSRF (XSRF-TOKEN). Client đọc giá trị cookie và gửi lại ở header X-XSRF-TOKEN cho mọi
	 * request ghi, kể cả đăng nhập. Thiếu cookie (ví dụ mở lại trình duyệt) thì gọi lại endpoint này.
	 */
	@GetMapping("/csrf")
	ResponseEntity<Void> csrf(CsrfToken csrfToken) {
		// Đọc giá trị để buộc Spring Security tạo token và ghi cookie.
		csrfToken.getToken();
		return ResponseEntity.noContent().build();
	}

	@PostMapping("/login")
	ResponseEntity<UserResponse> login(@Valid @RequestBody LoginRequest request) {
		AuthService.LoginResult result = authService.login(request.identifier(), request.password(), request.mfaCode());
		return ResponseEntity.ok()
				.header(HttpHeaders.SET_COOKIE, sessionCookie(result.session().token(), properties.sessionAbsoluteTimeout()).toString())
				.body(userConverter.toResponse(result.user()));
	}

	@PostMapping("/logout")
	ResponseEntity<Void> logout(@AuthenticationPrincipal AuthenticatedUser principal) {
		authService.logout(principal);
		return ResponseEntity.noContent()
				.header(HttpHeaders.SET_COOKIE, sessionCookie("", Duration.ZERO).toString())
				.build();
	}

	/** Đổi mật khẩu của chính mình; mọi phiên khác bị đăng xuất, phiên hiện tại giữ nguyên. */
	@PostMapping("/change-password")
	ResponseEntity<Void> changePassword(@AuthenticationPrincipal AuthenticatedUser principal, @Valid @RequestBody ChangePasswordRequest request) {
		authService.changePassword(principal, request.currentPassword(), request.newPassword());
		return ResponseEntity.noContent().build();
	}

	/** Công khai (người dùng chưa đăng nhập được): quyền đổi mật khẩu đến từ token dùng một lần. */
	@PostMapping("/password-link")
	ResponseEntity<Void> redeemPasswordLink(@Valid @RequestBody RedeemPasswordLinkRequest request) {
		passwordLinkService.redeem(request.token(), request.newPassword());
		return ResponseEntity.noContent().build();
	}

	@GetMapping("/me")
	UserResponse me(@AuthenticationPrincipal AuthenticatedUser principal) {
		return userConverter.toResponse(userService.getActiveUser(principal.userId()));
	}

	/** Cookie phiên: HttpOnly (JS không đọc được), Secure theo cấu hình, SameSite=Lax. Hạn cookie = hạn tuyệt đối của phiên. */
	private ResponseCookie sessionCookie(String value, Duration maxAge) {
		return ResponseCookie.from(properties.cookieName(), value)
				.httpOnly(true)
				.secure(properties.cookieSecure())
				.sameSite("Lax")
				.path("/")
				.maxAge(maxAge)
				.build();
	}

}
