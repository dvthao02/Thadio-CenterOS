package com.classos.platform.account;

import java.util.UUID;

import org.springframework.context.annotation.Profile;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.classos.common.auth.AuthenticatedUser;
import com.classos.common.web.PageResponse;
import com.classos.identity.access.Permission;
import com.classos.identity.account.PasswordLinkService.IssuedLink;
import com.classos.identity.account.UserStatus;
import com.classos.security.RequirePlatformPermission;

import jakarta.validation.Valid;

/** Hỗ trợ tài khoản cho quản trị platform. Handler phải {@code public} để kiểm quyền có hiệu lực. */
@RestController
@RequestMapping("/api/v1/platform/users")
@Profile("!migrate-platform")
public class AccountSupportController {

	private final AccountSupportService service;

	AccountSupportController(AccountSupportService service) {
		this.service = service;
	}

	@GetMapping
	@RequirePlatformPermission(Permission.PLATFORM_USER_MANAGE)
	public PageResponse<AccountListItem> list(@RequestParam(name = "status", required = false) UserStatus status,
			@RequestParam(name = "q", required = false) String query,
			@RequestParam(name = "page", defaultValue = "0") int page,
			@RequestParam(name = "size", defaultValue = "20") int size) {
		return service.list(status, query, page, size);
	}

	@PostMapping
	@RequirePlatformPermission(Permission.PLATFORM_USER_MANAGE)
	public ResponseEntity<CreatedAccount> create(@Valid @RequestBody AccountRequests.Create request,
			@AuthenticationPrincipal AuthenticatedUser principal) {
		return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore())
				.body(service.create(request.identifier(), request.displayName(), principal.userId()));
	}

	@GetMapping("/{userId}")
	@RequirePlatformPermission(Permission.PLATFORM_USER_MANAGE)
	public AccountDetailResponse get(@PathVariable("userId") UUID userId, @AuthenticationPrincipal AuthenticatedUser principal) {
		return service.get(userId, principal.userId());
	}

	@PostMapping("/{userId}/disable")
	@RequirePlatformPermission(Permission.PLATFORM_USER_MANAGE)
	public AccountDetailResponse disable(@PathVariable("userId") UUID userId, @Valid @RequestBody AccountActionRequest request,
			@AuthenticationPrincipal AuthenticatedUser principal) {
		return service.disable(userId, principal.userId(), request.reason());
	}

	@PostMapping("/{userId}/enable")
	@RequirePlatformPermission(Permission.PLATFORM_USER_MANAGE)
	public AccountDetailResponse enable(@PathVariable("userId") UUID userId, @Valid @RequestBody AccountActionRequest request,
			@AuthenticationPrincipal AuthenticatedUser principal) {
		return service.enable(userId, principal.userId(), request.reason());
	}

	@PostMapping("/{userId}/revoke-sessions")
	@RequirePlatformPermission(Permission.PLATFORM_USER_MANAGE)
	public AccountDetailResponse revokeSessions(@PathVariable("userId") UUID userId, @Valid @RequestBody AccountActionRequest request,
			@AuthenticationPrincipal AuthenticatedUser principal) {
		return service.revokeSessions(userId, principal.userId(), request.reason());
	}

	@PostMapping("/{userId}/mfa/reset")
	@RequirePlatformPermission(Permission.PLATFORM_USER_MANAGE)
	public AccountDetailResponse resetMfa(@PathVariable("userId") UUID userId, @Valid @RequestBody AccountActionRequest request,
			@AuthenticationPrincipal AuthenticatedUser principal) {
		return service.resetMfa(userId, principal.userId(), request.reason());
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
