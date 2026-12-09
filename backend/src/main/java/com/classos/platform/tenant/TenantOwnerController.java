package com.classos.platform.tenant;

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

/** Chủ của một trung tâm. Xác nhận mật khẩu chạy ở đây, ngoài transaction nghiệp vụ. Handler phải {@code public}. */
@RestController
@RequestMapping("/api/v1/platform/tenants/{id}/owners")
@Profile("!migrate-platform")
public class TenantOwnerController {

	private final AuthService authService;
	private final TenantOwnerService service;

	TenantOwnerController(AuthService authService, TenantOwnerService service) {
		this.authService = authService;
		this.service = service;
	}

	@PostMapping
	@RequirePlatformPermission(Permission.PLATFORM_OWNER_MANAGE)
	public ResponseEntity<TenantOwnerResult> add(@PathVariable("id") UUID id, @Valid @RequestBody TenantOwnerRequests.Add request,
			@AuthenticationPrincipal AuthenticatedUser principal) {
		authService.confirmIdentity(principal, request.confirmation().password(), request.confirmation().mfaCode());
		return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore())
				.body(service.add(id, request.identifier(), request.displayName(), request.useExistingAccount(), principal.userId()));
	}

	@PostMapping("/{userId}/remove")
	@RequirePlatformPermission(Permission.PLATFORM_OWNER_MANAGE)
	public TenantDetailResponse remove(@PathVariable("id") UUID id, @PathVariable("userId") UUID userId,
			@Valid @RequestBody TenantOwnerRequests.Remove request, @AuthenticationPrincipal AuthenticatedUser principal) {
		authService.confirmIdentity(principal, request.confirmation().password(), request.confirmation().mfaCode());
		return service.remove(id, userId);
	}

}
