package com.classos.management.settings;

import java.util.UUID;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.classos.identity.access.Permission;
import com.classos.management.shared.CurrentAccess;
import com.classos.security.RequireTenantPermission;

/** Gói dịch vụ của chính tổ chức (để hiện "còn N ngày dùng thử", "đã dùng X/Y học viên"). Chỉ người thêm được học viên (OWNER, MANAGER) xem. */
@RestController
@RequestMapping("/api/v1/tenants/{tenantId}/subscription")
@Profile("!migrate-platform")
@ConditionalOnProperty(prefix = "classos.tenancy", name = "enabled", havingValue = "true", matchIfMissing = true)
public class PlanUsageController {

	private final PlanUsageService service;

	PlanUsageController(PlanUsageService service) {
		this.service = service;
	}

	@GetMapping
	@RequireTenantPermission(Permission.STUDENT_CREATE)
	public PlanUsageResponse get(@PathVariable("tenantId") UUID tenantId) {
		return service.get(CurrentAccess.get());
	}

}
