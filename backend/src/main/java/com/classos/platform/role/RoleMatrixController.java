package com.classos.platform.role;

import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.classos.identity.access.Permission;
import com.classos.security.RequirePlatformPermission;

/**
 * Bảng vai trò và quyền của hệ thống, chỉ để xem (đổi bằng migration, ADR-014). Không có dữ liệu của người dùng nào.
 * Handler phải {@code public}.
 */
@RestController
@RequestMapping("/api/v1/platform/roles")
@Profile("!migrate-platform")
public class RoleMatrixController {

	private final RoleMatrixService service;

	RoleMatrixController(RoleMatrixService service) {
		this.service = service;
	}

	@GetMapping
	@RequirePlatformPermission(Permission.PLATFORM_TENANT_READ)
	public RoleMatrixService.Matrix get() {
		return service.matrix();
	}

}
