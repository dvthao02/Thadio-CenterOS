package com.classos.management.probe;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.classos.identity.access.Permission;
import com.classos.security.RequirePlatformPermission;
import com.classos.security.RequireTenantPermission;

/** Controller thăm dò CHỈ có trong test: đọc dữ liệu tenant qua HTTP thật, đi qua đủ bộ kiểm quyền và tenant context. */
@RestController
@RequestMapping("/api/v1")
@Profile("!migrate-platform")
@ConditionalOnProperty(prefix = "classos.tenancy", name = "enabled", havingValue = "true", matchIfMissing = true)
public class TenantProbeController {

	private final TenantProbeService service;

	TenantProbeController(TenantProbeService service) {
		this.service = service;
	}

	@GetMapping("/tenants/{tenantId}/probe/branches")
	@RequireTenantPermission(Permission.STUDENT_READ)
	public Map<String, Object> branches(@PathVariable("tenantId") UUID tenantId) {
		List<String> names = service.branchNames();
		return Map.of("branches", names, "snapshot", service.snapshot());
	}

	/** Cố ý sai: endpoint platform gọi service tenant. Phải đóng cửa (500), không đọc được gì. */
	@GetMapping("/platform/probe/tenant-data")
	@RequirePlatformPermission(Permission.PLATFORM_TENANT_READ)
	public List<String> platformTouchesTenantData() {
		return service.branchNames();
	}

}
