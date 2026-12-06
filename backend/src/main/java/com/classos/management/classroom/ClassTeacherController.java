package com.classos.management.classroom;

import java.util.List;
import java.util.UUID;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.classos.identity.access.Permission;
import com.classos.management.shared.CurrentAccess;
import com.classos.security.RequireTenantPermission;

@RestController
@RequestMapping("/api/v1/tenants/{tenantId}/classes/{classId}/teachers")
@Profile("!migrate-platform")
@ConditionalOnProperty(prefix = "classos.tenancy", name = "enabled", havingValue = "true", matchIfMissing = true)
public class ClassTeacherController {

	private final ClassTeacherService service;

	ClassTeacherController(ClassTeacherService service) {
		this.service = service;
	}

	@GetMapping
	@RequireTenantPermission(Permission.CLASS_READ)
	public List<ClassTeacherResponse> list(@PathVariable("tenantId") UUID tenantId, @PathVariable("classId") UUID classId) {
		return service.list(CurrentAccess.get(), classId);
	}

	@PutMapping("/{teacherId}")
	@RequireTenantPermission(Permission.CLASS_MANAGE)
	public List<ClassTeacherResponse> assign(@PathVariable("tenantId") UUID tenantId, @PathVariable("classId") UUID classId,
			@PathVariable("teacherId") UUID teacherId) {
		return service.assign(CurrentAccess.get(), classId, teacherId);
	}

	@PostMapping("/{teacherId}/remove")
	@RequireTenantPermission(Permission.CLASS_MANAGE)
	public List<ClassTeacherResponse> remove(@PathVariable("tenantId") UUID tenantId, @PathVariable("classId") UUID classId,
			@PathVariable("teacherId") UUID teacherId) {
		return service.remove(CurrentAccess.get(), classId, teacherId);
	}

}
