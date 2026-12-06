package com.classos.management.enrollment;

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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.classos.identity.access.Permission;
import com.classos.management.shared.CurrentAccess;
import com.classos.security.RequireTenantPermission;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/tenants/{tenantId}")
@Profile("!migrate-platform")
@ConditionalOnProperty(prefix = "classos.tenancy", name = "enabled", havingValue = "true", matchIfMissing = true)
public class EnrollmentController {

	private final EnrollmentService service;

	EnrollmentController(EnrollmentService service) {
		this.service = service;
	}

	@GetMapping("/classes/{classId}/enrollments")
	@RequireTenantPermission(Permission.CLASS_READ)
	public List<EnrollmentResponse> listByClass(@PathVariable("tenantId") UUID tenantId, @PathVariable("classId") UUID classId,
			@RequestParam(name = "status", required = false) EnrollmentStatus status) {
		return service.listByClass(CurrentAccess.get(), classId, status);
	}

	@PostMapping("/classes/{classId}/enrollments")
	@ResponseStatus(HttpStatus.CREATED)
	@RequireTenantPermission(Permission.ENROLLMENT_MANAGE)
	public EnrollmentResponse enroll(@PathVariable("tenantId") UUID tenantId, @PathVariable("classId") UUID classId,
			@Valid @RequestBody CreateEnrollmentRequest request) {
		return service.enroll(CurrentAccess.get(), classId, request);
	}

	@PostMapping("/classes/{classId}/enrollments/{enrollmentId}/end")
	@RequireTenantPermission(Permission.ENROLLMENT_MANAGE)
	public EnrollmentResponse end(@PathVariable("tenantId") UUID tenantId, @PathVariable("classId") UUID classId,
			@PathVariable("enrollmentId") UUID enrollmentId, @RequestBody(required = false) EndEnrollmentRequest request) {
		return service.end(CurrentAccess.get(), classId, enrollmentId, request == null ? null : request.effectiveTo());
	}

	@GetMapping("/students/{studentId}/enrollments")
	@RequireTenantPermission(Permission.STUDENT_READ)
	public List<EnrollmentResponse> listByStudent(@PathVariable("tenantId") UUID tenantId, @PathVariable("studentId") UUID studentId,
			@RequestParam(name = "status", required = false) EnrollmentStatus status) {
		return service.listByStudent(CurrentAccess.get(), studentId, status);
	}

}
