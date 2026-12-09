package com.classos.platform.tenant;

import java.util.UUID;

import org.springframework.context.annotation.Profile;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.classos.common.auth.AuthenticatedUser;
import com.classos.common.web.PageResponse;
import com.classos.identity.access.Permission;
import com.classos.identity.account.AuthService;
import com.classos.identity.account.PasswordLinkService.IssuedLink;
import com.classos.security.RequirePlatformPermission;

import jakarta.validation.Valid;

/** Tài khoản của một trung tâm. Xác nhận mật khẩu chạy ở đây, ngoài transaction nghiệp vụ. Handler phải {@code public}. */
@RestController
@RequestMapping("/api/v1/platform/tenants/{id}/members")
@Profile("!migrate-platform")
public class TenantMemberController {

	/** {@code passwordLink} chỉ có khi vừa tạo tài khoản mới. */
	public record Added(IssuedLink passwordLink) {
	}

	private final AuthService authService;
	private final TenantMemberService service;

	TenantMemberController(AuthService authService, TenantMemberService service) {
		this.authService = authService;
		this.service = service;
	}

	@GetMapping
	@RequirePlatformPermission(Permission.PLATFORM_USER_READ)
	public PageResponse<TenantMemberResponse> list(@PathVariable("id") UUID id,
			@RequestParam(name = "guardians", defaultValue = "false") boolean guardians, @RequestParam(name = "q", required = false) String query,
			@RequestParam(name = "page", defaultValue = "0") int page, @RequestParam(name = "size", defaultValue = "20") int size) {
		return service.list(id, guardians, query, page, size);
	}

	@PostMapping
	@RequirePlatformPermission(Permission.PLATFORM_OWNER_MANAGE)
	public ResponseEntity<Added> add(@PathVariable("id") UUID id, @Valid @RequestBody TenantMemberRequests.Add request,
			@AuthenticationPrincipal AuthenticatedUser principal) {
		authService.confirmIdentity(principal, request.confirmation().password(), request.confirmation().mfaCode());
		return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore())
				.body(new Added(service.add(id, request, principal.userId())));
	}

	@PostMapping("/{userId}/remove")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@RequirePlatformPermission(Permission.PLATFORM_OWNER_MANAGE)
	public void remove(@PathVariable("id") UUID id, @PathVariable("userId") UUID userId,
			@Valid @RequestBody TenantMemberRequests.Remove request, @AuthenticationPrincipal AuthenticatedUser principal) {
		authService.confirmIdentity(principal, request.confirmation().password(), request.confirmation().mfaCode());
		service.remove(id, userId);
	}

}
