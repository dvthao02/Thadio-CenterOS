package com.classos.platform.role;

import java.util.UUID;

import org.springframework.context.annotation.Profile;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.classos.common.auth.AuthenticatedUser;
import com.classos.identity.access.Permission;
import com.classos.identity.account.AuthService;
import com.classos.identity.account.IdentityConfirmation;
import com.classos.security.RequirePlatformPermission;

import jakarta.validation.Valid;

/**
 * Bảng phân quyền của ClassOS. Xác nhận mật khẩu chạy ở đây, ngoài transaction nghiệp vụ, để lần nhập sai vẫn được đếm.
 * Handler phải {@code public}.
 */
@RestController
@RequestMapping("/api/v1/platform/access")
@Profile("!migrate-platform")
public class StaffRoleController {

	private final AuthService authService;
	private final StaffRoleService service;

	StaffRoleController(AuthService authService, StaffRoleService service) {
		this.authService = authService;
		this.service = service;
	}

	@GetMapping
	@RequirePlatformPermission(Permission.PLATFORM_ACCESS_MANAGE)
	public StaffRoleService.Overview overview() {
		return service.overview();
	}

	@PostMapping("/roles")
	@RequirePlatformPermission(Permission.PLATFORM_ACCESS_MANAGE)
	public StaffRoleService.Overview create(@Valid @RequestBody StaffRoleRequests.Create request,
			@AuthenticationPrincipal AuthenticatedUser principal) {
		confirm(principal, request.confirmation());
		return service.create(request.name());
	}

	@PutMapping("/roles")
	@RequirePlatformPermission(Permission.PLATFORM_ACCESS_MANAGE)
	public StaffRoleService.Overview save(@Valid @RequestBody StaffRoleRequests.Save request,
			@AuthenticationPrincipal AuthenticatedUser principal) {
		confirm(principal, request.confirmation());
		return service.save(request.roles());
	}

	@PostMapping("/roles/{roleId}/delete")
	@RequirePlatformPermission(Permission.PLATFORM_ACCESS_MANAGE)
	public StaffRoleService.Overview delete(@PathVariable("roleId") UUID roleId, @Valid @RequestBody StaffRoleRequests.Confirm request,
			@AuthenticationPrincipal AuthenticatedUser principal) {
		confirm(principal, request.confirmation());
		return service.delete(roleId);
	}

	@PostMapping("/staff")
	@RequirePlatformPermission(Permission.PLATFORM_ACCESS_MANAGE)
	public ResponseEntity<StaffRoleService.Added> add(@Valid @RequestBody StaffRoleRequests.AddStaff request,
			@AuthenticationPrincipal AuthenticatedUser principal) {
		confirm(principal, request.confirmation());
		return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore())
				.body(service.add(request.identifier(), request.displayName(), request.roleIds(), principal.userId()));
	}

	@PutMapping("/staff/{userId}")
	@RequirePlatformPermission(Permission.PLATFORM_ACCESS_MANAGE)
	public StaffRoleService.Overview change(@PathVariable("userId") UUID userId, @Valid @RequestBody StaffRoleRequests.AssignStaff request,
			@AuthenticationPrincipal AuthenticatedUser principal) {
		confirm(principal, request.confirmation());
		return service.change(userId, request.roleIds());
	}

	private void confirm(AuthenticatedUser principal, IdentityConfirmation confirmation) {
		authService.confirmIdentity(principal, confirmation.password(), confirmation.mfaCode());
	}

}
