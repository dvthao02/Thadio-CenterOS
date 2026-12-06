package com.classos.management.fee;

import java.util.UUID;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.classos.common.web.PageResponse;
import com.classos.identity.access.Permission;
import com.classos.management.shared.CurrentAccess;
import com.classos.management.shared.RecordStatus;
import com.classos.security.RequireTenantPermission;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/tenants/{tenantId}/fee-policies")
@Profile("!migrate-platform")
@ConditionalOnProperty(prefix = "classos.tenancy", name = "enabled", havingValue = "true", matchIfMissing = true)
public class FeePolicyController {

	private final FeePolicyService service;

	FeePolicyController(FeePolicyService service) {
		this.service = service;
	}

	@GetMapping
	@RequireTenantPermission(Permission.TUITION_READ)
	public PageResponse<FeePolicyResponse> list(@PathVariable("tenantId") UUID tenantId,
			@RequestParam(name = "status", required = false) RecordStatus status,
			@RequestParam(name = "type", required = false) FeePolicyType type,
			@RequestParam(name = "q", required = false) String query,
			@RequestParam(name = "page", defaultValue = "0") int page,
			@RequestParam(name = "size", defaultValue = "20") int size) {
		return service.list(CurrentAccess.get(), status, type, query, page, size);
	}

	@GetMapping("/{id}")
	@RequireTenantPermission(Permission.TUITION_READ)
	public FeePolicyResponse get(@PathVariable("tenantId") UUID tenantId, @PathVariable("id") UUID id) {
		return service.get(CurrentAccess.get(), id);
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	@RequireTenantPermission(Permission.TUITION_MANAGE)
	public FeePolicyResponse create(@PathVariable("tenantId") UUID tenantId, @Valid @RequestBody CreateFeePolicyRequest request) {
		return service.create(CurrentAccess.get(), request);
	}

	@PatchMapping("/{id}")
	@RequireTenantPermission(Permission.TUITION_MANAGE)
	public FeePolicyResponse update(@PathVariable("tenantId") UUID tenantId, @PathVariable("id") UUID id,
			@Valid @RequestBody UpdateFeePolicyRequest request) {
		return service.update(CurrentAccess.get(), id, request);
	}

	@PostMapping("/{id}/archive")
	@RequireTenantPermission(Permission.TUITION_MANAGE)
	public FeePolicyResponse archive(@PathVariable("tenantId") UUID tenantId, @PathVariable("id") UUID id) {
		return service.archive(CurrentAccess.get(), id);
	}

	@PostMapping("/{id}/restore")
	@RequireTenantPermission(Permission.TUITION_MANAGE)
	public FeePolicyResponse restore(@PathVariable("tenantId") UUID tenantId, @PathVariable("id") UUID id) {
		return service.restore(CurrentAccess.get(), id);
	}

}
