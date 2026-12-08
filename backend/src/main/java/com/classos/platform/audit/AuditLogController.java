package com.classos.platform.audit;

import java.time.LocalDate;
import java.util.UUID;

import org.springframework.context.annotation.Profile;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.classos.common.web.PageResponse;
import com.classos.identity.access.Permission;
import com.classos.security.RequirePlatformPermission;

/** Xem nhật ký audit của platform. Cố ý chỉ có GET. Handler phải {@code public} để kiểm quyền có hiệu lực. */
@RestController
@RequestMapping("/api/v1/platform/audit-events")
@Profile("!migrate-platform")
public class AuditLogController {

	private final AuditLogService service;

	AuditLogController(AuditLogService service) {
		this.service = service;
	}

	@GetMapping
	@RequirePlatformPermission(Permission.PLATFORM_AUDIT_READ)
	public PageResponse<AuditLogEntry> search(@RequestParam(name = "category", required = false) AuditLogCategory category,
			@RequestParam(name = "action", required = false) String action,
			@RequestParam(name = "userId", required = false) UUID userId,
			@RequestParam(name = "tenantId", required = false) UUID tenantId,
			@RequestParam(name = "from", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
			@RequestParam(name = "to", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
			@RequestParam(name = "page", defaultValue = "0") int page,
			@RequestParam(name = "size", defaultValue = "20") int size) {
		return service.search(category, action, userId, tenantId, from, to, page, size);
	}

}
