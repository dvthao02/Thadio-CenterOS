package com.classos.management.guardian;

import java.util.List;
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
import com.classos.management.shared.CurrentAccess;
import com.classos.security.RequireTenantPermission;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/tenants/{tenantId}/students/{studentId}/guardians")
@Profile("!migrate-platform")
@ConditionalOnProperty(prefix = "classos.tenancy", name = "enabled", havingValue = "true", matchIfMissing = true)
public class GuardianLinkController {

	private final GuardianLinkService service;

	GuardianLinkController(GuardianLinkService service) {
		this.service = service;
	}

	@GetMapping
	@RequireTenantPermission(Permission.GUARDIAN_MANAGE)
	public List<GuardianLinkResponse> list(@PathVariable("tenantId") UUID tenantId, @PathVariable("studentId") UUID studentId) {
		return service.list(CurrentAccess.get(), studentId);
	}

	@PutMapping("/{guardianId}")
	@RequireTenantPermission(Permission.GUARDIAN_MANAGE)
	public List<GuardianLinkResponse> link(@PathVariable("tenantId") UUID tenantId, @PathVariable("studentId") UUID studentId,
			@PathVariable("guardianId") UUID guardianId, @Valid @RequestBody LinkGuardianRequest request) {
		return service.link(CurrentAccess.get(), studentId, guardianId, request);
	}

	@PostMapping("/{guardianId}/revoke")
	@RequireTenantPermission(Permission.GUARDIAN_MANAGE)
	public List<GuardianLinkResponse> revoke(@PathVariable("tenantId") UUID tenantId, @PathVariable("studentId") UUID studentId,
			@PathVariable("guardianId") UUID guardianId) {
		return service.revoke(CurrentAccess.get(), studentId, guardianId);
	}

}
