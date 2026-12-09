package com.classos.platform.care;

import java.util.List;
import java.util.UUID;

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
import com.classos.security.RequirePlatformPermission;

import jakarta.validation.Valid;

/** Chăm sóc khách: chỉ quản trị platform. Không có endpoint nào cho trung tâm. */
@RestController
@RequestMapping("/api/v1/platform")
@Profile("!migrate-platform")
public class CareController {

	private final CareService service;

	CareController(CareService service) {
		this.service = service;
	}

	@GetMapping("/tenants/{id}/usage")
	@RequirePlatformPermission(Permission.PLATFORM_TENANT_READ)
	public CareResponses.Usage usage(@PathVariable("id") UUID id) {
		return service.usage(id);
	}

	@GetMapping("/customer-health")
	@RequirePlatformPermission(Permission.PLATFORM_TENANT_READ)
	public CareResponses.Customers customers() {
		return service.customers();
	}

	@GetMapping("/tenants/{id}/care-notes")
	@RequirePlatformPermission(Permission.PLATFORM_SUPPORT_READ)
	public List<CareResponses.Note> notes(@PathVariable("id") UUID id) {
		return service.notes(id);
	}

	@PostMapping("/tenants/{id}/care-notes")
	@ResponseStatus(HttpStatus.CREATED)
	@RequirePlatformPermission(Permission.PLATFORM_SUPPORT_MANAGE)
	public CareResponses.Note add(@PathVariable("id") UUID id, @Valid @RequestBody CareRequests.Create request) {
		return service.add(id, request);
	}

	@GetMapping("/care-notes/due")
	@RequirePlatformPermission(Permission.PLATFORM_SUPPORT_READ)
	public CareResponses.Due due() {
		return service.due();
	}

	@PostMapping("/care-notes/{noteId}/done")
	@RequirePlatformPermission(Permission.PLATFORM_SUPPORT_MANAGE)
	public CareResponses.Note complete(@PathVariable("noteId") UUID noteId) {
		return service.complete(noteId);
	}

}
