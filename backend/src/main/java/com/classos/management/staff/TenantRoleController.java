package com.classos.management.staff;

import java.util.UUID;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.classos.identity.access.Permission;
import com.classos.identity.membership.TenantRole;
import com.classos.identity.membership.TenantRoleService;
import com.classos.security.RequireTenantPermission;

import jakarta.validation.Valid;

/** Bảng phân quyền của trung tâm. Dùng {@code membership.manage}: chỉ chủ có và không tích được cho vai khác. */
@RestController
@RequestMapping("/api/v1/tenants/{tenantId}/roles")
@Profile("!migrate-platform")
@ConditionalOnProperty(prefix = "classos.tenancy", name = "enabled", havingValue = "true", matchIfMissing = true)
public class TenantRoleController {

	private final TenantRoleService service;

	TenantRoleController(TenantRoleService service) {
		this.service = service;
	}

	@GetMapping
	@RequireTenantPermission(Permission.MEMBERSHIP_MANAGE)
	public TenantRoleService.Table table(@PathVariable("tenantId") UUID tenantId) {
		return service.table(tenantId);
	}

	@PutMapping("/system/{role}")
	@RequireTenantPermission(Permission.MEMBERSHIP_MANAGE)
	public TenantRoleService.Table changeSystemRole(@PathVariable("tenantId") UUID tenantId, @PathVariable("role") TenantRole role,
			@Valid @RequestBody RoleRequests.SystemRole request) {
		return service.changeSystemRole(tenantId, role, request.permissions(), request.version());
	}

	@PostMapping
	@RequireTenantPermission(Permission.MEMBERSHIP_MANAGE)
	public TenantRoleService.Table create(@PathVariable("tenantId") UUID tenantId, @Valid @RequestBody RoleRequests.Create request) {
		return service.create(tenantId, request.name(), request.dataScope());
	}

	@PutMapping("/{roleId}")
	@RequireTenantPermission(Permission.MEMBERSHIP_MANAGE)
	public TenantRoleService.Table update(@PathVariable("tenantId") UUID tenantId, @PathVariable("roleId") UUID roleId,
			@Valid @RequestBody RoleRequests.Update request) {
		return service.update(tenantId, roleId, request.name(), request.permissions(), request.version());
	}

	@PostMapping("/{roleId}/delete")
	@RequireTenantPermission(Permission.MEMBERSHIP_MANAGE)
	public TenantRoleService.Table delete(@PathVariable("tenantId") UUID tenantId, @PathVariable("roleId") UUID roleId) {
		return service.delete(tenantId, roleId);
	}

}
