package com.classos.platform.system;

import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.classos.common.web.PageResponse;
import com.classos.identity.access.Permission;
import com.classos.security.RequirePlatformPermission;

/** Tình trạng worker, việc tạo database và phiên bản database. Chỉ siêu dữ liệu platform. Handler phải {@code public}. */
@RestController
@RequestMapping("/api/v1/platform/system")
@Profile("!migrate-platform")
public class SystemController {

	private final SystemService service;

	SystemController(SystemService service) {
		this.service = service;
	}

	@GetMapping("/health")
	@RequirePlatformPermission(Permission.PLATFORM_TENANT_READ)
	public SystemResponses.Health health() {
		return service.health();
	}

	@GetMapping("/jobs")
	@RequirePlatformPermission(Permission.PLATFORM_TENANT_READ)
	public PageResponse<ProvisionJobRow> jobs(@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "20") int size) {
		return service.jobs(page, size);
	}

	@GetMapping("/databases")
	@RequirePlatformPermission(Permission.PLATFORM_TENANT_READ)
	public SystemResponses.Schemas schemas(@RequestParam(defaultValue = "0") int page,
			@RequestParam(defaultValue = "20") int size) {
		return service.schemas(page, size);
	}

}
