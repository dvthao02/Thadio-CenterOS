package com.classos.management.student;

import java.util.Map;
import java.util.UUID;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.classos.identity.access.Permission;
import com.classos.management.shared.CurrentAccess;
import com.classos.security.RequireTenantPermission;

/** Xuất dữ liệu cá nhân của một học viên theo yêu cầu. Chỉ OWNER ({@code data.export}); phản hồi là tệp tải về, không cache. */
@RestController
@RequestMapping("/api/v1/tenants/{tenantId}/students/{studentId}")
@Profile("!migrate-platform")
@ConditionalOnProperty(prefix = "classos.tenancy", name = "enabled", havingValue = "true", matchIfMissing = true)
public class StudentExportController {

	private final StudentExportService service;

	StudentExportController(StudentExportService service) {
		this.service = service;
	}

	@GetMapping("/data-export")
	@RequireTenantPermission(Permission.DATA_EXPORT)
	public ResponseEntity<Map<String, Object>> export(@PathVariable("tenantId") UUID tenantId, @PathVariable("studentId") UUID studentId) {
		return ResponseEntity.ok()
				.header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"du-lieu-hoc-vien-" + studentId + ".json\"")
				.header(HttpHeaders.CACHE_CONTROL, "no-store")
				.body(service.export(CurrentAccess.get(), studentId));
	}

}
