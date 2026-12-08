package com.classos.platform.diagnostics;

import java.util.UUID;

import org.springframework.context.annotation.Profile;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.classos.common.auth.AuthenticatedUser;
import com.classos.common.web.PageResponse;
import com.classos.identity.access.Permission;
import com.classos.security.RequirePlatformPermission;

import jakarta.validation.Valid;

/** Developer Console: log kỹ thuật có quyền riêng, không dùng chung quyền xem tổ chức. Handler phải {@code public}. */
@RestController
@RequestMapping("/api/v1/platform/errors")
@Profile("!migrate-platform")
public class DiagnosticsController {

	private final DiagnosticsService service;

	DiagnosticsController(DiagnosticsService service) {
		this.service = service;
	}

	@GetMapping
	@RequirePlatformPermission(Permission.PLATFORM_DIAGNOSTICS_MANAGE)
	public PageResponse<DiagnosticsResponses.Item> list(@RequestParam(name = "status", required = false) ErrorStatus status,
			@RequestParam(name = "source", required = false) ErrorSource source,
			@RequestParam(name = "q", required = false) String query,
			@RequestParam(name = "page", defaultValue = "0") int page,
			@RequestParam(name = "size", defaultValue = "20") int size) {
		return service.list(status, source, query, page, size);
	}

	@GetMapping("/{id}")
	@RequirePlatformPermission(Permission.PLATFORM_DIAGNOSTICS_MANAGE)
	public DiagnosticsResponses.Detail detail(@PathVariable("id") UUID id) {
		return service.detail(id);
	}

	@PostMapping("/{id}/status")
	@RequirePlatformPermission(Permission.PLATFORM_DIAGNOSTICS_MANAGE)
	public DiagnosticsResponses.Detail changeStatus(@PathVariable("id") UUID id, @Valid @RequestBody DiagnosticsRequests.ChangeStatus request,
			@AuthenticationPrincipal AuthenticatedUser principal) {
		return service.changeStatus(id, request.status(), principal.userId());
	}

}
