package com.classos.platform.support;

import java.util.UUID;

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
import com.classos.security.RequirePlatformPermission;

import jakarta.validation.Valid;

/** Sổ hỗ trợ nội bộ: chỉ PLATFORM_ADMIN. Không có endpoint nào cho trung tâm. */
@RestController
@RequestMapping("/api/v1/platform/support-cases")
@Profile("!migrate-platform")
public class SupportController {

	private final SupportService service;

	SupportController(SupportService service) {
		this.service = service;
	}

	@GetMapping
	@RequirePlatformPermission(Permission.PLATFORM_SUPPORT_MANAGE)
	public PageResponse<SupportResponses.Item> list(@RequestParam(name = "status", required = false) SupportStatus status,
			@RequestParam(name = "tenantId", required = false) UUID tenantId,
			@RequestParam(name = "page", defaultValue = "0") int page,
			@RequestParam(name = "size", defaultValue = "20") int size) {
		return service.list(status, tenantId, page, size);
	}

	@GetMapping("/{id}")
	@RequirePlatformPermission(Permission.PLATFORM_SUPPORT_MANAGE)
	public SupportResponses.Detail detail(@PathVariable("id") UUID id) {
		return service.detail(id);
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	@RequirePlatformPermission(Permission.PLATFORM_SUPPORT_MANAGE)
	public SupportResponses.Detail create(@Valid @RequestBody SupportRequests.Create request) {
		return service.create(request);
	}

	@PostMapping("/{id}/notes")
	@ResponseStatus(HttpStatus.CREATED)
	@RequirePlatformPermission(Permission.PLATFORM_SUPPORT_MANAGE)
	public SupportResponses.Detail addNote(@PathVariable("id") UUID id, @Valid @RequestBody SupportRequests.AddNote request) {
		return service.addNote(id, request);
	}

	@PatchMapping("/{id}")
	@RequirePlatformPermission(Permission.PLATFORM_SUPPORT_MANAGE)
	public SupportResponses.Detail changeStatus(@PathVariable("id") UUID id, @Valid @RequestBody SupportRequests.ChangeStatus request) {
		return service.changeStatus(id, request);
	}

}
