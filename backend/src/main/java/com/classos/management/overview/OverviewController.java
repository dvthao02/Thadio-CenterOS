package com.classos.management.overview;

import java.util.UUID;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.classos.common.web.PageResponse;
import com.classos.identity.access.Permission;
import com.classos.management.overview.OverviewResponses.ClassCard;
import com.classos.management.overview.OverviewResponses.StudentCard;
import com.classos.management.shared.CurrentAccess;
import com.classos.management.shared.RecordStatus;
import com.classos.security.RequireTenantPermission;

@RestController
@RequestMapping("/api/v1/tenants/{tenantId}")
@Profile("!migrate-platform")
@ConditionalOnProperty(prefix = "classos.tenancy", name = "enabled", havingValue = "true", matchIfMissing = true)
public class OverviewController {

	private final OverviewService service;

	OverviewController(OverviewService service) {
		this.service = service;
	}

	@GetMapping("/classes/overview")
	@RequireTenantPermission(Permission.CLASS_READ)
	public PageResponse<ClassCard> classes(@PathVariable("tenantId") UUID tenantId,
			@RequestParam(name = "status", required = false) ClassCardStatus status,
			@RequestParam(name = "q", required = false) String query,
			@RequestParam(name = "page", defaultValue = "0") int page,
			@RequestParam(name = "size", defaultValue = "50") int size) {
		return service.classes(CurrentAccess.get(), status == null ? null : status.name(), query, page, size);
	}

	@GetMapping("/students/overview")
	@RequireTenantPermission(Permission.STUDENT_READ)
	public PageResponse<StudentCard> students(@PathVariable("tenantId") UUID tenantId,
			@RequestParam(name = "status", required = false) RecordStatus status,
			@RequestParam(name = "q", required = false) String query,
			@RequestParam(name = "classId", required = false) UUID classId,
			@RequestParam(name = "hasDebt", defaultValue = "false") boolean hasDebt,
			@RequestParam(name = "page", defaultValue = "0") int page,
			@RequestParam(name = "size", defaultValue = "20") int size) {
		return service.students(CurrentAccess.get(), status == null ? null : status.name(), query, classId, hasDebt, page, size);
	}

}
