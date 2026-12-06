package com.classos.management.fee;

import java.util.List;
import java.util.UUID;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.classos.identity.access.Permission;
import com.classos.management.shared.CurrentAccess;
import com.classos.security.RequireTenantPermission;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/tenants/{tenantId}/classes/{classId}/enrollments/{enrollmentId}/fee-policies")
@Profile("!migrate-platform")
@ConditionalOnProperty(prefix = "classos.tenancy", name = "enabled", havingValue = "true", matchIfMissing = true)
public class FeeAssignmentController {

	private final FeeAssignmentService service;

	FeeAssignmentController(FeeAssignmentService service) {
		this.service = service;
	}

	@GetMapping
	@RequireTenantPermission(Permission.TUITION_READ)
	public List<FeeAssignmentResponse> list(@PathVariable("tenantId") UUID tenantId, @PathVariable("classId") UUID classId,
			@PathVariable("enrollmentId") UUID enrollmentId) {
		return service.list(CurrentAccess.get(), classId, enrollmentId);
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	@RequireTenantPermission(Permission.TUITION_MANAGE)
	public FeeAssignmentResponse assign(@PathVariable("tenantId") UUID tenantId, @PathVariable("classId") UUID classId,
			@PathVariable("enrollmentId") UUID enrollmentId, @Valid @RequestBody AssignFeePolicyRequest request) {
		return service.assign(CurrentAccess.get(), classId, enrollmentId, request);
	}

}
