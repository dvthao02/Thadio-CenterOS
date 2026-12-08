package com.classos.platform.announcement;

import java.util.List;
import java.util.UUID;

import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.classos.identity.access.AccessContext;
import com.classos.identity.access.Permission;
import com.classos.platform.announcement.AnnouncementResponses.Notice;
import com.classos.security.RequireTenantPermission;
import com.classos.tenancy.TenantScoped;

import jakarta.servlet.http.HttpServletRequest;

/**
 * Thông báo đang hiện cho nhân sự của một trung tâm. {@code branch.read} là quyền mọi vai trò nhân sự đều có, phụ huynh thì không.
 * Dữ liệu nằm ở schema platform nên controller thuộc vùng platform, nhưng quyền vẫn là quyền thành viên của trung tâm.
 */
@RestController
@RequestMapping("/api/v1/tenants/{tenantId}/announcements")
@Profile("!migrate-platform")
public class TenantAnnouncementController {

	private final AnnouncementService service;

	TenantAnnouncementController(AnnouncementService service) {
		this.service = service;
	}

	@GetMapping
	@RequireTenantPermission(Permission.BRANCH_READ)
	public List<Notice> visible(@PathVariable("tenantId") UUID tenantId,
			HttpServletRequest request) {
		AccessContext access = (AccessContext) request.getAttribute(TenantScoped.REQUEST_ATTRIBUTE);
		return service.visible(access.tenantId(), access.roles().contains("OWNER") || access.roles().contains("MANAGER"));
	}

}
