package com.classos.management.classroom;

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
import com.classos.security.RequireTenantPermission;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/tenants/{tenantId}/classes")
@Profile("!migrate-platform")
@ConditionalOnProperty(prefix = "classos.tenancy", name = "enabled", havingValue = "true", matchIfMissing = true)
public class ClassroomController {

	private final ClassroomService service;

	ClassroomController(ClassroomService service) {
		this.service = service;
	}

	@GetMapping
	@RequireTenantPermission(Permission.CLASS_READ)
	public PageResponse<ClassroomResponse> list(@PathVariable("tenantId") UUID tenantId,
			@RequestParam(name = "status", required = false) ClassStatus status,
			@RequestParam(name = "q", required = false) String query,
			@RequestParam(name = "page", defaultValue = "0") int page,
			@RequestParam(name = "size", defaultValue = "20") int size) {
		return service.list(CurrentAccess.get(), status, query, page, size);
	}

	@GetMapping("/{id}")
	@RequireTenantPermission(Permission.CLASS_READ)
	public ClassroomResponse get(@PathVariable("tenantId") UUID tenantId, @PathVariable("id") UUID id) {
		return service.get(CurrentAccess.get(), id);
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	@RequireTenantPermission(Permission.CLASS_MANAGE)
	public ClassroomResponse create(@PathVariable("tenantId") UUID tenantId, @Valid @RequestBody CreateClassroomRequest request) {
		return service.create(request);
	}

	@PatchMapping("/{id}")
	@RequireTenantPermission(Permission.CLASS_MANAGE)
	public ClassroomResponse update(@PathVariable("tenantId") UUID tenantId, @PathVariable("id") UUID id,
			@Valid @RequestBody UpdateClassroomRequest request) {
		return service.update(CurrentAccess.get(), id, request);
	}

	@PostMapping("/{id}/status")
	@RequireTenantPermission(Permission.CLASS_MANAGE)
	public ClassroomResponse changeStatus(@PathVariable("tenantId") UUID tenantId, @PathVariable("id") UUID id,
			@Valid @RequestBody ChangeClassStatusRequest request) {
		return service.changeStatus(CurrentAccess.get(), id, request.target(), request.effectiveTo());
	}

}
