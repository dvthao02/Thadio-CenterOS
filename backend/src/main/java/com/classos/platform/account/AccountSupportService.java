package com.classos.platform.account;

import java.util.UUID;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.classos.common.error.ApiException;
import com.classos.common.error.ErrorCode;
import com.classos.identity.account.PasswordLinkService;
import com.classos.identity.account.UserService;
import com.classos.identity.membership.MembershipService;

@Service
@Profile("!migrate-platform")
class AccountSupportService {

	private final UserService userService;
	private final MembershipService membershipService;
	private final PasswordLinkService passwordLinkService;

	AccountSupportService(UserService userService, MembershipService membershipService, PasswordLinkService passwordLinkService) {
		this.userService = userService;
		this.membershipService = membershipService;
		this.passwordLinkService = passwordLinkService;
	}

	/**
	 * Không cấp link cho tài khoản quản trị platform (kể cả của chính mình): một quản trị không được chiếm tài khoản
	 * quản trị khác qua đường này. Quyền quản trị vẫn chỉ cấp bằng dòng lệnh (ADR-015).
	 */
	@Transactional(transactionManager = "platformTransactionManager")
	PasswordLinkService.IssuedLink issuePasswordLink(UUID userId, UUID actorUserId) {
		if (!userService.isActive(userId)) {
			throw new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy tài khoản đang hoạt động.");
		}
		if (!membershipService.listMyPlatformPermissions(userId).isEmpty()) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Không đặt lại mật khẩu của tài khoản quản trị platform bằng link.");
		}
		return passwordLinkService.issue(userId, actorUserId);
	}

}
