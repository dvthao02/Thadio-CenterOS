package com.classos.platform.dashboard;

import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.classos.identity.access.Permission;
import com.classos.security.RequirePlatformPermission;

/** Số liệu tổng quan cho quản trị. Chỉ siêu dữ liệu platform, không đọc schema trung tâm. Handler phải {@code public}. */
@RestController
@RequestMapping("/api/v1/platform/dashboard")
@Profile("!migrate-platform")
public class DashboardController {

	private final DashboardService service;

	DashboardController(DashboardService service) {
		this.service = service;
	}

	@GetMapping
	@RequirePlatformPermission(Permission.PLATFORM_TENANT_READ)
	public DashboardResponse get() {
		return service.get();
	}

}
