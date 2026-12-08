package com.classos.management.staff;

import java.util.List;
import java.util.UUID;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.classos.identity.access.Permission;
import com.classos.security.RequireTenantPermission;

import jakarta.validation.Valid;

/** Nhân sự của tổ chức. Chỉ role có {@code membership.manage} (OWNER). */
@RestController
@RequestMapping("/api/v1/tenants/{tenantId}/members")
@Profile("!migrate-platform")
@ConditionalOnProperty(prefix = "classos.tenancy", name = "enabled", havingValue = "true", matchIfMissing = true)
public class StaffController {

	private final StaffService service;

	StaffController(StaffService service) {
		this.service = service;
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

}
