package com.classos.platform.tenant;

import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.springframework.context.annotation.Profile;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.classos.audit.AuditAction;
import com.classos.audit.AuditService;
import com.classos.common.error.ApiException;
import com.classos.common.error.ErrorCode;
import com.classos.common.persistence.LikeTerms;
import com.classos.common.web.PageResponse;
import com.classos.identity.account.PasswordLinkService;
import com.classos.identity.account.PasswordLinkService.IssuedLink;
import com.classos.identity.account.User;
import com.classos.identity.account.UserService;
import com.classos.identity.membership.MembershipService;
import com.classos.identity.membership.MembershipStatus;
import com.classos.identity.membership.TenantRole;
import com.classos.tenancy.registry.Tenant;
import com.classos.tenancy.registry.TenantMapper;
import com.classos.tenancy.registry.TenantStatus;

/**
 * Tài khoản đăng nhập của một trung tâm, nhìn từ màn quản trị. Chỉ đọc và ghi metadata platform, không chạm dữ liệu trong schema trung tâm.
 * Thêm nhân sự là mở dữ liệu của trung tâm cho người đó nên: người thao tác xác nhận lại mật khẩu (ở controller), có audit, và tài khoản
 * nhân viên ClassOS không bao giờ được thêm. Chủ được thêm, gỡ ở {@link TenantOwnerService}; phụ huynh do trung tâm quản lý.
 */
@Service
@Profile("!migrate-platform")
class TenantMemberService {

	private static final int MAX_PAGE_SIZE = 100;
	private static final Set<TenantRole> ADDABLE = EnumSet.of(TenantRole.MANAGER, TenantRole.TEACHER, TenantRole.ACCOUNTANT);

	private final TenantMemberMapper mapper;
	private final TenantMapper tenants;
	private final UserService userService;
	private final MembershipService membershipService;
	private final PasswordLinkService passwordLinkService;
	private final AuditService auditService;

	TenantMemberService(TenantMemberMapper mapper, TenantMapper tenants, UserService userService, MembershipService membershipService,
			PasswordLinkService passwordLinkService, AuditService auditService) {
		this.mapper = mapper;
		this.tenants = tenants;
		this.userService = userService;
		this.membershipService = membershipService;
		this.passwordLinkService = passwordLinkService;
		this.auditService = auditService;
	}

	@Transactional(readOnly = true, transactionManager = "platformTransactionManager")
	PageResponse<TenantMemberResponse> list(UUID tenantId, boolean guardians, String query, int page, int size) {
		if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "Tham số phân trang không hợp lệ: page >= 0 và 1 <= size <= " + MAX_PAGE_SIZE + ".");
		}
		if (query != null && query.length() > LikeTerms.MAX_LENGTH) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "Từ khóa tìm kiếm quá dài.");
		}
		requireTenant(tenantId);
		LikeTerms terms = LikeTerms.of(query);
		var items = mapper.search(tenantId, guardians, terms.text(), terms.digits(), size, (long) page * size).stream()
				.map(TenantMemberResponse::of).toList();
		return new PageResponse<>(items, page, size, mapper.count(tenantId, guardians, terms.text(), terms.digits()));
	}

	/** Trả link đặt mật khẩu khi vừa tạo tài khoản mới, {@code null} khi dùng tài khoản có sẵn. */
	@Transactional(transactionManager = "platformTransactionManager")
	IssuedLink add(UUID tenantId, TenantMemberRequests.Add request, UUID actorUserId) {
		if (!ADDABLE.containsAll(request.roles())) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "Chỉ thêm được vai Quản lý, Giáo viên hoặc Kế toán ở đây.");
		}
		requireOpenTenant(tenantId);
		Optional<User> existing = userService.findActiveByIdentifier(request.identifier());
		if (existing.isEmpty()) {
			User user = createUser(request.identifier(), request.displayName());
			auditService.record(AuditAction.USER_CREATED, user.getId(), tenantId, null, null, null);
			membershipService.grant(tenantId, user.getId(), request.roles());
			return passwordLinkService.issue(user.getId(), actorUserId);
		}
		UUID userId = existing.get().getId();
		if (!membershipService.listMyPlatformPermissions(userId).isEmpty()) {
			throw conflict("Tài khoản nhân viên ClassOS không được thêm vào trung tâm.");
		}
		Optional<MembershipService.Member> member = activeMember(tenantId, userId);
		if (member.isPresent() && isStaff(member.get())) {
			throw conflict("Người này đã là nhân sự của trung tâm. Chủ trung tâm đổi vai ở màn Nhân sự.");
		}
		ExistingAccount.requireConfirmed(existing.get(), request.useExistingAccount());
		if (member.isEmpty()) {
			membershipService.grant(tenantId, userId, request.roles());
		}
		else {
			// Phụ huynh được nhận làm nhân sự: giữ vai phụ huynh.
			Set<TenantRole> roles = EnumSet.copyOf(request.roles());
			roles.add(TenantRole.GUARDIAN);
			membershipService.replaceRoles(tenantId, userId, roles);
		}
		return null;
	}

	/** Gỡ mọi vai nhân sự; ai còn là phụ huynh thì giữ vai đó, không thì thu hồi membership. */
	@Transactional(transactionManager = "platformTransactionManager")
	void remove(UUID tenantId, UUID userId) {
		requireOpenTenant(tenantId);
		MembershipService.Member member = activeMember(tenantId, userId)
				.orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy thành viên."));
		if (member.roles().contains(TenantRole.OWNER)) {
			throw conflict("Người này là chủ trung tâm. Dùng \"Gỡ quyền chủ\".");
		}
		if (!isStaff(member)) {
			throw conflict("Tài khoản phụ huynh do trung tâm quản lý ở hồ sơ học viên.");
		}
		if (member.roles().contains(TenantRole.GUARDIAN)) {
			membershipService.replaceRoles(tenantId, userId, EnumSet.of(TenantRole.GUARDIAN), Set.of());
		}
		else {
			membershipService.revoke(tenantId, userId);
		}
	}

	private Optional<MembershipService.Member> activeMember(UUID tenantId, UUID userId) {
		return membershipService.listMembers(tenantId).stream()
				.filter(member -> member.userId().equals(userId) && member.status() == MembershipStatus.ACTIVE)
				.findFirst();
	}

	private static boolean isStaff(MembershipService.Member member) {
		return !member.customRoles().isEmpty() || member.roles().stream().anyMatch(role -> role != TenantRole.GUARDIAN);
	}

	private User createUser(String identifier, String displayName) {
		if (displayName == null || displayName.isBlank()) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "Chưa có tài khoản này. Nhập tên để tạo tài khoản mới.");
		}
		try {
			return userService.createAwaitingPassword(identifier, displayName);
		}
		catch (DuplicateKeyException ex) {
			throw conflict("Email hoặc số điện thoại này đã thuộc một tài khoản khác.");
		}
	}

	private Tenant requireTenant(UUID tenantId) {
		return tenants.findById(tenantId).orElseThrow(() -> new ApiException(ErrorCode.TENANT_NOT_FOUND, "Không tìm thấy tổ chức."));
	}

	private void requireOpenTenant(UUID tenantId) {
		if (requireTenant(tenantId).getStatus() == TenantStatus.ARCHIVED) {
			throw conflict("Tổ chức đã lưu trữ, không đổi người được.");
		}
	}

	private static ApiException conflict(String message) {
		return new ApiException(ErrorCode.RESOURCE_CONFLICT, message);
	}

}
