package com.classos.platform.announcement;

import java.util.UUID;

import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.classos.common.web.PageResponse;
import com.classos.identity.access.Permission;
import com.classos.platform.announcement.AnnouncementResponses.AdminItem;
import com.classos.security.RequirePlatformPermission;

import jakarta.validation.Valid;

/** Soạn và gỡ thông báo gửi trung tâm: cùng quyền với việc hỗ trợ khách hàng. */
@RestController
@RequestMapping("/api/v1/platform/announcements")
@Profile("!migrate-platform")
public class AnnouncementAdminController {

	private final AnnouncementService service;

	AnnouncementAdminController(AnnouncementService service) {
		this.service = service;
	}

	@GetMapping
	@RequirePlatformPermission(Permission.PLATFORM_SUPPORT_READ)
	public PageResponse<AdminItem> list(@RequestParam(name = "page", defaultValue = "0") int page,
			@RequestParam(name = "size", defaultValue = "20") int size) {
		return service.list(page, size);
	}

	@PostMapping
	@RequirePlatformPermission(Permission.PLATFORM_ANNOUNCEMENT_MANAGE)
	public ResponseEntity<AdminItem> publish(@Valid @RequestBody AnnouncementRequests.Publish request) {
		return ResponseEntity.status(HttpStatus.CREATED).body(service.publish(request));
	}

	@PostMapping("/{id}/stop")
	@RequirePlatformPermission(Permission.PLATFORM_ANNOUNCEMENT_MANAGE)
	public AdminItem stop(@PathVariable("id") UUID id) {
		return service.stop(id);
	}

}
