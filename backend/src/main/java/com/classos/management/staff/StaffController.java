package com.classos.management.staff;

import java.util.List;
import java.util.UUID;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.classos.common.auth.AuthenticatedUser;
import com.classos.identity.access.Permission;
import com.classos.identity.account.AuthService;
import com.classos.identity.account.IdentityConfirmation;
import com.classos.identity.account.PasswordLinkService;
import com.classos.identity.account.PasswordLinkService.CenterAudience;
import com.classos.identity.account.PasswordLinkService.IssuedLink;
import com.classos.security.RequireTenantPermission;

import jakarta.validation.Valid;

/** Nhân sự của tổ chức. Chỉ role có {@code membership.manage} (OWNER). */
@RestController
@RequestMapping("/api/v1/tenants/{tenantId}/members")
@Profile("!migrate-platform")
@ConditionalOnProperty(prefix = "classos.tenancy", name = "enabled", havingValue = "true", matchIfMissing = true)
public class StaffController {

	private final StaffService service;

	private final AuthService authService;
	private final PasswordLinkService passwordLinks;

	StaffController(StaffService service, AuthService authService, PasswordLinkService passwordLinks) {
		this.service = service;
		this.authService = authService;
		this.passwordLinks = passwordLinks;
	}

	@GetMapping
	@RequireTenantPermission(Permission.MEMBERSHIP_MANAGE)
	public List<MemberResponse> list(@PathVariable("tenantId") UUID tenantId) {
		return service.list(tenantId);
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	@RequireTenantPermission(Permission.MEMBERSHIP_MANAGE)
	public MemberResponse add(@PathVariable("tenantId") UUID tenantId, @Valid @RequestBody AddMemberRequest request) {
		return service.add(tenantId, request);
	}

	@PutMapping("/{userId}/roles")
	@RequireTenantPermission(Permission.MEMBERSHIP_MANAGE)
	public MemberResponse changeRoles(@PathVariable("tenantId") UUID tenantId, @PathVariable("userId") UUID userId,
			@Valid @RequestBody ChangeMemberRolesRequest request) {
		return service.changeRoles(tenantId, userId, request.roles(), request.customRoleIds());
	}

	@PutMapping("/{userId}/teacher")
	@RequireTenantPermission(Permission.MEMBERSHIP_MANAGE)
	public MemberResponse linkTeacher(@PathVariable("tenantId") UUID tenantId, @PathVariable("userId") UUID userId,
			@RequestBody LinkTeacherRequest request) {
		return service.linkTeacher(tenantId, userId, request.teacherId());
	}

	@PostMapping("/{userId}/revoke")
	@RequireTenantPermission(Permission.MEMBERSHIP_MANAGE)
	public MemberResponse revoke(@PathVariable("tenantId") UUID tenantId, @PathVariable("userId") UUID userId) {
		return service.revoke(tenantId, userId);
	}

	/**
	 * Link đặt mật khẩu mới cho nhân sự quên mật khẩu. Cầm link là vào được tài khoản nên người cấp nhập lại mật khẩu của mình;
	 * token chỉ trả đúng lần này.
	 */
	@PostMapping("/{userId}/password-link")
	@RequireTenantPermission(Permission.MEMBERSHIP_MANAGE)
	public ResponseEntity<IssuedLink> issuePasswordLink(@PathVariable("tenantId") UUID tenantId, @PathVariable("userId") UUID userId,
			@Valid @RequestBody IdentityConfirmation confirmation, @AuthenticationPrincipal AuthenticatedUser principal) {
		authService.confirmIdentity(principal, confirmation.password(), confirmation.mfaCode());
		return ResponseEntity.status(HttpStatus.CREATED)
				.cacheControl(CacheControl.noStore())
				.body(passwordLinks.issueForCenter(tenantId, userId, principal.userId(), CenterAudience.STAFF));
	}

}
