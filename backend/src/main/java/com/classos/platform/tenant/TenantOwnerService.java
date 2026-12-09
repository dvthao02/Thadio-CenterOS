package com.classos.platform.tenant;

import java.util.UUID;

import org.springframework.context.annotation.Profile;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.classos.audit.AuditAction;
import com.classos.audit.AuditService;
import com.classos.common.error.ApiException;
import com.classos.common.error.ErrorCode;
import com.classos.identity.account.PasswordLinkService;
import com.classos.identity.account.PasswordLinkService.IssuedLink;
import com.classos.identity.account.User;
import com.classos.identity.account.UserService;
import com.classos.identity.membership.MembershipService;
import com.classos.tenancy.registry.Tenant;
import com.classos.tenancy.registry.TenantMapper;
import com.classos.tenancy.registry.TenantStatus;

/**
 * Thêm và gỡ chủ trung tâm từ màn quản trị. Chủ xem được toàn bộ dữ liệu của trung tâm, nên: người thao tác phải xác nhận lại mật khẩu,
 * mọi thay đổi có audit, và tài khoản quản trị platform (kể cả chính mình) không bao giờ được làm chủ.
 */
@Service
@Profile("!migrate-platform")
class TenantOwnerService {

	private final TenantMapper tenants;
	private final TenantService tenantService;
	private final UserService userService;
	private final MembershipService membershipService;
	private final PasswordLinkService passwordLinkService;
	private final AuditService auditService;

	TenantOwnerService(TenantMapper tenants, TenantService tenantService, UserService userService, MembershipService membershipService,
			PasswordLinkService passwordLinkService, AuditService auditService) {
		this.tenants = tenants;
		this.tenantService = tenantService;
		this.userService = userService;
		this.membershipService = membershipService;
		this.passwordLinkService = passwordLinkService;
		this.auditService = auditService;
	}

	@Transactional(transactionManager = "platformTransactionManager")
	TenantOwnerResult add(UUID tenantId, String identifier, String displayName, Boolean useExistingAccount, UUID actorUserId) {
		requireOpenTenant(tenantId);
		var existing = userService.findActiveByIdentifier(identifier);
		IssuedLink link = null;
		User owner;
		if (existing.isPresent()) {
			owner = existing.get();
			if (!membershipService.listMyPlatformPermissions(owner.getId()).isEmpty()) {
				throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Tài khoản quản trị platform không được làm chủ trung tâm.");
			}
			ExistingAccount.requireConfirmed(owner, useExistingAccount);
		}
		else {
			if (displayName == null || displayName.isBlank()) {
				throw new ApiException(ErrorCode.VALIDATION_FAILED, "Chưa có tài khoản này. Nhập tên chủ để tạo tài khoản mới.");
			}
			try {
				owner = userService.createAwaitingPassword(identifier, displayName);
			}
			catch (DuplicateKeyException ex) {
				throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Email hoặc số điện thoại này đã thuộc một tài khoản khác.");
			}
			auditService.record(AuditAction.USER_CREATED, owner.getId(), tenantId, null, null, null);
			link = passwordLinkService.issue(owner.getId(), actorUserId);
		}
		membershipService.addOwner(tenantId, owner.getId());
		return new TenantOwnerResult(tenantService.getDetail(tenantId), link);
	}

	@Transactional(transactionManager = "platformTransactionManager")
	TenantDetailResponse remove(UUID tenantId, UUID userId) {
		requireOpenTenant(tenantId);
		membershipService.removeOwner(tenantId, userId);
		return tenantService.getDetail(tenantId);
	}

	private void requireOpenTenant(UUID tenantId) {
		Tenant tenant = tenants.findById(tenantId)
				.orElseThrow(() -> new ApiException(ErrorCode.TENANT_NOT_FOUND, "Không tìm thấy tổ chức."));
		if (tenant.getStatus() == TenantStatus.ARCHIVED) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Tổ chức đã lưu trữ, không đổi chủ được.");
		}
	}

}
