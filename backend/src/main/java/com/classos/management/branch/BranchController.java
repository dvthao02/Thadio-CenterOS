package com.classos.management.branch;

import java.util.List;
import java.util.UUID;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.classos.identity.access.Permission;
import com.classos.security.RequireTenantPermission;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/tenants/{tenantId}/branches")
@Profile("!migrate-platform")
@ConditionalOnProperty(prefix = "classos.tenancy", name = "enabled", havingValue = "true", matchIfMissing = true)
public class BranchController {

	private final BranchService service;

	BranchController(BranchService service) {
		this.service = service;
	}

	@GetMapping
	@RequireTenantPermission(Permission.BRANCH_READ)
	public List<BranchResponse> list(@PathVariable("tenantId") UUID tenantId) {
		return service.list();
	}

	@PatchMapping("/{id}")
	@RequireTenantPermission(Permission.BRANCH_MANAGE)
	public BranchResponse rename(@PathVariable("tenantId") UUID tenantId, @PathVariable("id") UUID id,
			@Valid @RequestBody UpdateBranchRequest request) {
		return service.rename(id, request);
	}

}
