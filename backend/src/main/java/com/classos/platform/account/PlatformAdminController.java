package com.classos.platform.account;

import java.util.UUID;

import org.springframework.context.annotation.Profile;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.classos.common.auth.AuthenticatedUser;
import com.classos.identity.access.Permission;
import com.classos.identity.account.AuthService;
import com.classos.security.RequirePlatformPermission;

import jakarta.validation.Valid;

/**
 * Thêm và gỡ quản trị platform. Cả hai đều phải nhập lại mật khẩu: kiểm tra chạy ở đây, ngoài transaction nghiệp vụ,
 * để lần nhập sai vẫn được đếm. Handler phải {@code public}.
 */
@RestController
@RequestMapping("/api/v1/platform/admins")
@Profile("!migrate-platform")
public class PlatformAdminController {

	private final AuthService authService;
	private final AccountSupportService service;

	PlatformAdminController(AuthService authService, AccountSupportService service) {
		this.authService = authService;
		this.service = service;
	}

	@PostMapping
	@RequirePlatformPermission(Permission.PLATFORM_ACCESS_MANAGE)
	public ResponseEntity<CreatedAccount> add(@Valid @RequestBody AccountRequests.AddAdmin request,
			@AuthenticationPrincipal AuthenticatedUser principal) {
		authService.confirmIdentity(principal, request.confirmation().password(), request.confirmation().mfaCode());
		return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore())
				.body(service.addPlatformAdmin(request.identifier(), request.displayName(), principal.userId()));
	}

	@PostMapping("/{userId}/remove")
	@RequirePlatformPermission(Permission.PLATFORM_ACCESS_MANAGE)
	public AccountDetailResponse remove(@PathVariable("userId") UUID userId, @Valid @RequestBody AccountRequests.Confirm request,
			@AuthenticationPrincipal AuthenticatedUser principal) {
		authService.confirmIdentity(principal, request.confirmation().password(), request.confirmation().mfaCode());
		return service.removePlatformAdmin(userId, principal.userId());
	}

}
