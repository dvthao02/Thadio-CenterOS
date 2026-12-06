package com.classos.management.schedule;

import java.time.LocalDate;
import java.util.UUID;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.format.annotation.DateTimeFormat;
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
@RequestMapping("/api/v1/tenants/{tenantId}")
@Profile("!migrate-platform")
@ConditionalOnProperty(prefix = "classos.tenancy", name = "enabled", havingValue = "true", matchIfMissing = true)
public class ClassSessionController {

	private final ClassSessionService service;

	ClassSessionController(ClassSessionService service) {
		this.service = service;
	}

	@GetMapping("/classes/{classId}/sessions")
	@RequireTenantPermission(Permission.CLASS_READ)
	public PageResponse<ClassSessionResponse> listByClass(@PathVariable("tenantId") UUID tenantId, @PathVariable("classId") UUID classId,
			@RequestParam(name = "status", required = false) ClassSessionStatus status,
			@RequestParam(name = "from", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
			@RequestParam(name = "to", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
			@RequestParam(name = "page", defaultValue = "0") int page, @RequestParam(name = "size", defaultValue = "50") int size) {
		return service.listByClass(CurrentAccess.get(), classId, status, from, to, page, size);
	}

	@GetMapping("/sessions")
	@RequireTenantPermission(Permission.CLASS_READ)
	public PageResponse<ClassSessionResponse> calendar(@PathVariable("tenantId") UUID tenantId,
			@RequestParam(name = "classId", required = false) UUID classId,
			@RequestParam(name = "status", required = false) ClassSessionStatus status,
			@RequestParam(name = "from", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
			@RequestParam(name = "to", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
			@RequestParam(name = "page", defaultValue = "0") int page, @RequestParam(name = "size", defaultValue = "50") int size) {
		return service.calendar(CurrentAccess.get(), classId, status, from, to, page, size);
	}

	@GetMapping("/classes/{classId}/sessions/{id}")
	@RequireTenantPermission(Permission.CLASS_READ)
	public ClassSessionResponse get(@PathVariable("tenantId") UUID tenantId, @PathVariable("classId") UUID classId, @PathVariable("id") UUID id) {
		return service.get(CurrentAccess.get(), classId, id);
	}

	@PostMapping("/classes/{classId}/sessions")
	@ResponseStatus(HttpStatus.CREATED)
	@RequireTenantPermission(Permission.SCHEDULE_MANAGE)
	public ClassSessionResponse create(@PathVariable("tenantId") UUID tenantId, @PathVariable("classId") UUID classId,
			@Valid @RequestBody CreateClassSessionRequest request) {
		return service.create(CurrentAccess.get(), classId, request);
	}

	@PostMapping("/classes/{classId}/sessions/generate")
	@RequireTenantPermission(Permission.SCHEDULE_MANAGE)
	public GenerateClassSessionsResponse generate(@PathVariable("tenantId") UUID tenantId, @PathVariable("classId") UUID classId,
			@Valid @RequestBody GenerateClassSessionsRequest request) {
		return service.generate(CurrentAccess.get(), classId, request);
	}

	@PatchMapping("/classes/{classId}/sessions/{id}")
	@RequireTenantPermission(Permission.SCHEDULE_MANAGE)
	public ClassSessionResponse update(@PathVariable("tenantId") UUID tenantId, @PathVariable("classId") UUID classId, @PathVariable("id") UUID id,
			@Valid @RequestBody UpdateClassSessionRequest request) {
		return service.update(CurrentAccess.get(), classId, id, request);
	}

	@PostMapping("/classes/{classId}/sessions/{id}/cancel")
	@RequireTenantPermission(Permission.SCHEDULE_MANAGE)
	public ClassSessionResponse cancel(@PathVariable("tenantId") UUID tenantId, @PathVariable("classId") UUID classId, @PathVariable("id") UUID id,
			@Valid @RequestBody(required = false) CancelClassSessionRequest request) {
		return service.cancel(CurrentAccess.get(), classId, id, request == null ? null : request.reason());
	}

}
