package com.classos.platform.account;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.UUID;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.classos.audit.ReasonCode;
import com.classos.common.error.ApiException;
import com.classos.common.error.ErrorCode;
import com.classos.common.persistence.LikeTerms;
import com.classos.common.web.PageResponse;
import com.classos.identity.account.AccountControlService;
import com.classos.identity.account.PasswordLinkService;
import com.classos.identity.account.UserService;
import com.classos.identity.account.UserStatus;
import com.classos.identity.membership.MembershipService;

/**
 * Hỗ trợ tài khoản cho quản trị platform. Quy tắc chung: không ai tự thao tác trên tài khoản của mình; không lấy được
 * tài khoản quản trị khác (không cấp link, không gỡ MFA; hiện chưa có lệnh nào làm thay việc này).
 * Khóa, mở và đăng xuất quản trị khác thì được, nhưng luôn còn ít nhất một quản trị hoạt động.
 */
@Service
@Profile("!migrate-platform")
class AccountSupportService {

	private static final int MAX_PAGE_SIZE = 100;

	private final UserService userService;
	private final MembershipService membershipService;
	private final PasswordLinkService passwordLinkService;
	private final AccountControlService accountControl;
	private final AccountDirectoryMapper directory;
	private final Clock clock;

	AccountSupportService(UserService userService, MembershipService membershipService, PasswordLinkService passwordLinkService,
			AccountControlService accountControl, AccountDirectoryMapper directory, Clock clock) {
		this.userService = userService;
		this.membershipService = membershipService;
		this.passwordLinkService = passwordLinkService;
		this.accountControl = accountControl;
		this.directory = directory;
		this.clock = clock;
	}

	@Transactional(readOnly = true, transactionManager = "platformTransactionManager")
	PageResponse<AccountListItem> list(UserStatus status, String query, int page, int size) {
		if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED,
					"Tham số phân trang không hợp lệ: page >= 0 và 1 <= size <= " + MAX_PAGE_SIZE + ".");
		}
		if (query != null && query.length() > LikeTerms.MAX_LENGTH) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "Từ khóa tìm kiếm quá dài.");
		}
		LikeTerms terms = LikeTerms.of(query);
		String statusName = status == null ? null : status.name();
		var items = directory.search(statusName, terms.text(), terms.digits(), OffsetDateTime.now(clock), size, (long) page * size)
				.stream().map(AccountListItem::of).toList();
		return new PageResponse<>(items, page, size, directory.count(statusName, terms.text(), terms.digits()));
	}

	@Transactional(readOnly = true, transactionManager = "platformTransactionManager")
	AccountDetailResponse get(UUID userId, UUID actorUserId) {
		return AccountDetailResponse.of(find(userId), userId.equals(actorUserId), directory.findMemberships(userId));
	}

	@Transactional(transactionManager = "platformTransactionManager")
	AccountDetailResponse disable(UUID userId, UUID actorUserId, ReasonCode reason) {
		AccountRow target = findOther(userId, actorUserId);
		if (target.isHasPlatformRole() && !accountControl.lockActivePlatformAdmins().contains(actorUserId)) {
			throw conflict("Tài khoản của bạn không còn là quản trị đang hoạt động.");
		}
		if (!accountControl.disable(userId, reason)) {
			throw conflict("Tài khoản đã bị khóa từ trước.");
		}
		return get(userId, actorUserId);
	}

	@Transactional(transactionManager = "platformTransactionManager")
	AccountDetailResponse enable(UUID userId, UUID actorUserId, ReasonCode reason) {
		findOther(userId, actorUserId);
		if (!accountControl.enable(userId, reason)) {
			throw conflict("Tài khoản đang hoạt động, không cần mở.");
		}
		return get(userId, actorUserId);
	}

	@Transactional(transactionManager = "platformTransactionManager")
	AccountDetailResponse revokeSessions(UUID userId, UUID actorUserId, ReasonCode reason) {
		findOther(userId, actorUserId);
		accountControl.revokeSessions(userId, reason);
		return get(userId, actorUserId);
	}

	@Transactional(transactionManager = "platformTransactionManager")
	AccountDetailResponse resetMfa(UUID userId, UUID actorUserId, ReasonCode reason) {
		if (findOther(userId, actorUserId).isHasPlatformRole()) {
			throw conflict("Không gỡ xác thực hai lớp của quản trị platform trên màn hình này.");
		}
		if (!accountControl.resetMfa(userId, reason)) {
			throw conflict("Tài khoản này chưa bật xác thực hai lớp.");
		}
		return get(userId, actorUserId);
	}

	@Transactional(transactionManager = "platformTransactionManager")
	PasswordLinkService.IssuedLink issuePasswordLink(UUID userId, UUID actorUserId) {
		if (!userService.isActive(userId)) {
			throw new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy tài khoản đang hoạt động.");
		}
		if (!membershipService.listMyPlatformPermissions(userId).isEmpty()) {
			throw conflict("Không đặt lại mật khẩu của tài khoản quản trị platform bằng link.");
		}
		return passwordLinkService.issue(userId, actorUserId);
	}

	private AccountRow find(UUID userId) {
		return directory.findById(userId, OffsetDateTime.now(clock))
				.orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy tài khoản."));
	}

	private AccountRow findOther(UUID userId, UUID actorUserId) {
		if (userId.equals(actorUserId)) {
			throw conflict("Không thực hiện thao tác này trên chính tài khoản của bạn.");
		}
		return find(userId);
	}

	private static ApiException conflict(String message) {
		return new ApiException(ErrorCode.RESOURCE_CONFLICT, message);
	}

}
