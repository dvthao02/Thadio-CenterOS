package com.classos.management.guardian;

import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import com.classos.common.error.ApiException;
import com.classos.common.error.ErrorCode;
import com.classos.identity.access.AccessContext;
import com.classos.identity.account.IdentifierNormalizer;
import com.classos.identity.account.PasswordLinkService;
import com.classos.identity.account.PasswordLinkService.CenterAudience;
import com.classos.identity.account.PasswordLinkService.IssuedLink;
import com.classos.identity.account.User;
import com.classos.identity.account.UserService;
import com.classos.identity.membership.MembershipService;
import com.classos.identity.membership.MembershipStatus;
import com.classos.identity.membership.TenantRole;
import com.classos.management.shared.OrganizationScope;

import java.util.Set;

/**
 * Cấp/thu hồi quyền đăng nhập Learning Portal cho người giám hộ (BR-010, Q11 theo ủy quyền PO). Tài khoản và membership nằm ở platform (pool platform), liên kết
 * {@code guardians.user_id} nằm ở tenant (pool tenant): hai transaction riêng, nên thứ tự là kiểm tra điều kiện, tạo/tìm tài khoản, cấp membership GUARDIAN,
 * gắn liên kết; nếu bước gắn thua cuộc đua thì thu hồi membership vừa cấp. Thu hồi gỡ liên kết TRƯỚC (cắt quyền xem ngay) rồi mới thu hồi membership.
 */
@Service
@Profile("!migrate-platform")
@ConditionalOnProperty(prefix = "classos.tenancy", name = "enabled", havingValue = "true", matchIfMissing = true)
public class GuardianAccountService {

	private static final Logger log = LoggerFactory.getLogger(GuardianAccountService.class);

	private final GuardianAccountLinkService linkService;
	private final MembershipService membershipService;
	private final UserService userService;

	private final PasswordLinkService passwordLinks;

	GuardianAccountService(GuardianAccountLinkService linkService, MembershipService membershipService, UserService userService,
			PasswordLinkService passwordLinks) {
		this.passwordLinks = passwordLinks;
		this.linkService = linkService;
		this.membershipService = membershipService;
		this.userService = userService;
	}

	public GuardianAccountResponse get(AccessContext access, UUID guardianId) {
		requireScope(access);
		return describe(linkService.get(guardianId), null);
	}

	public GuardianAccountResponse grant(AccessContext access, UUID tenantId, UUID guardianId, GuardianAccountRequest request) {
		requireScope(access);
		Guardian guardian = linkService.requireLinkable(guardianId, null);
		String identifier = request.identifier().strip();
		User user = userService.findActiveByIdentifier(identifier).orElse(null);
		boolean created = false;
		if (user == null) {
			if (request.initialPassword() == null || request.initialPassword().isBlank()) {
				throw new ApiException(ErrorCode.RESOURCE_NOT_FOUND,
						"Chưa có tài khoản với email/số điện thoại này. Gửi kèm initialPassword để tạo tài khoản mới cho phụ huynh.");
			}
			boolean email = IdentifierNormalizer.looksLikeEmail(identifier);
			String name = request.displayName() != null && !request.displayName().isBlank() ? request.displayName() : guardian.getFullName();
			try {
				user = userService.createUser(email ? identifier : null, email ? null : identifier, name, request.initialPassword());
			}
			catch (DuplicateKeyException e) {
				throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Email/số điện thoại này vừa được đăng ký bởi yêu cầu khác. Hãy thử lại.");
			}
			created = true;
		}
		linkService.requireLinkable(guardianId, user.getId());
		membershipService.grant(tenantId, user.getId(), Set.of(TenantRole.GUARDIAN));
		boolean linked;
		try {
			linked = linkService.link(guardianId, user.getId());
		}
		catch (DuplicateKeyException e) {
			linked = false;
		}
		if (!linked) {
			membershipService.revoke(tenantId, user.getId());
			log.warn("Gắn tài khoản người giám hộ thất bại sau khi cấp membership, đã thu hồi: tenantId={} guardianId={} userId={}", tenantId, guardianId, user.getId());
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Người giám hộ hoặc tài khoản vừa được thay đổi bởi yêu cầu khác. Hãy tải lại rồi thử lại.");
		}
		log.info("Cấp tài khoản người giám hộ: tenantId={} guardianId={} userId={} newAccount={}", tenantId, guardianId, user.getId(), created);
		return describe(linkService.get(guardianId), created);
	}

	public GuardianAccountResponse revoke(AccessContext access, UUID tenantId, UUID guardianId) {
		requireScope(access);
		Guardian guardian = linkService.get(guardianId);
		UUID userId = guardian.getUserId();
		if (userId == null) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Người giám hộ chưa có tài khoản.");
		}
		linkService.unlink(guardianId);
		boolean onlyGuardian = membershipService.listMembers(tenantId).stream()
				.filter(member -> member.userId().equals(userId) && member.status() == MembershipStatus.ACTIVE)
				.anyMatch(member -> member.customRoles().isEmpty() && member.roles().stream().allMatch(role -> role == TenantRole.GUARDIAN));
		if (onlyGuardian) {
			membershipService.revoke(tenantId, userId);
		}
		log.info("Thu hồi tài khoản người giám hộ: tenantId={} guardianId={} userId={}", tenantId, guardianId, userId);
		return describe(linkService.get(guardianId), null);
	}

	/** Link đặt mật khẩu mới cho tài khoản của người giám hộ. */
	public IssuedLink issuePasswordLink(AccessContext access, UUID tenantId, UUID guardianId, UUID actorUserId) {
		requireScope(access);
		UUID userId = linkService.get(guardianId).getUserId();
		if (userId == null) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Người giám hộ chưa có tài khoản.");
		}
		return passwordLinks.issueForCenter(tenantId, userId, actorUserId, CenterAudience.GUARDIAN);
	}

	private GuardianAccountResponse describe(Guardian guardian, Boolean created) {
		if (guardian.getUserId() == null) {
			return new GuardianAccountResponse(guardian.getId(), false, null, null, null, null, null);
		}
		User user = userService.getActiveUser(guardian.getUserId());
		return new GuardianAccountResponse(guardian.getId(), true, user.getId(), user.getDisplayName(), user.getEmail(), user.getPhoneE164(), created);
	}

	private static void requireScope(AccessContext access) {
		if (!OrganizationScope.covers(access)) {
			throw new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy người giám hộ.");
		}
	}

}
