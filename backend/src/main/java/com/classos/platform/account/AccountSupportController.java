package com.classos.platform.account;

import java.util.UUID;

import org.springframework.context.annotation.Profile;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.classos.common.auth.AuthenticatedUser;
import com.classos.identity.access.Permission;
import com.classos.identity.account.PasswordLinkService.IssuedLink;
import com.classos.security.RequirePlatformPermission;

/** Hỗ trợ tài khoản cho quản trị platform. Handler phải {@code public} để kiểm quyền có hiệu lực. */
@RestController
@RequestMapping("/api/v1/platform/users")
@Profile("!migrate-platform")
public class AccountSupportController {

	private final AccountSupportService service;

	AccountSupportController(AccountSupportService service) {
		this.service = service;
	}

	/** Token chỉ trả đúng lần này; không lưu đệm ở trình duyệt hay proxy. */
	@PostMapping("/{userId}/password-link")
	@RequirePlatformPermission(Permission.PLATFORM_USER_MANAGE)
	public ResponseEntity<IssuedLink> issuePasswordLink(@PathVariable("userId") UUID userId,
			@AuthenticationPrincipal AuthenticatedUser principal) {
		return ResponseEntity.status(HttpStatus.CREATED)
				.cacheControl(CacheControl.noStore())
				.body(service.issuePasswordLink(userId, principal.userId()));
	}

}
