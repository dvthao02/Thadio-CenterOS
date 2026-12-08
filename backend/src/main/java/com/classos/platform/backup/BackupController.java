package com.classos.platform.backup;

import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.classos.identity.access.Permission;
import com.classos.security.RequirePlatformPermission;

/** Sao lưu: xem lịch sử và gửi yêu cầu. Cố ý không có endpoint tải tệp hay khôi phục. */
@RestController
@RequestMapping("/api/v1/platform/backups")
@Profile("!migrate-platform")
public class BackupController {

	private final BackupService service;

	BackupController(BackupService service) {
		this.service = service;
	}

	@GetMapping
	@RequirePlatformPermission(Permission.PLATFORM_BACKUP_MANAGE)
	public BackupResponses.Overview list(@RequestParam(name = "page", defaultValue = "0") int page,
			@RequestParam(name = "size", defaultValue = "20") int size) {
		return service.overview(page, size);
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	@RequirePlatformPermission(Permission.PLATFORM_BACKUP_MANAGE)
	public BackupResponses.Run request() {
		return service.request();
	}

}
