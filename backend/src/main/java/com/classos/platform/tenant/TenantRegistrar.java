package com.classos.platform.tenant;

import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

import org.springframework.context.annotation.Profile;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.classos.tenancy.registry.TenantMapper;
import com.classos.tenancy.registry.TenantStatus;
import com.classos.tenancy.registry.Tenant;
import com.classos.common.error.ApiException;
import com.classos.common.error.ErrorCode;
import com.classos.audit.AuditAction;
import com.classos.audit.AuditService;
import com.classos.identity.account.User;
import com.classos.identity.account.UserService;
import com.classos.identity.membership.MembershipService;
import com.classos.identity.membership.TenantRole;
import com.classos.platform.provisioning.ProvisionJobMapper;
import com.classos.platform.subscription.SubscriptionService;

/**
 * Một lần thử tạo tổ chức trong đúng một transaction: tenant (PROVISIONING) + membership OWNER + audit cùng thành công
 * hoặc cùng hoàn tác. Tách riêng khỏi {@link TenantRegistrationService} để mỗi lần thử có transaction riêng
 * (PostgreSQL hủy cả transaction khi vi phạm ràng buộc, nên không thể thử lại bên trong cùng transaction).
 */
@Service
@Profile("!migrate-platform")
class TenantRegistrar {

	private final TenantMapper tenantMapper;
	private final UserService userService;
	private final MembershipService membershipService;
	private final AuditService auditService;
	private final ProvisionJobMapper provisionJobMapper;
	private final SubscriptionService subscriptionService;

	TenantRegistrar(TenantMapper tenantMapper, UserService userService, MembershipService membershipService,
			AuditService auditService, ProvisionJobMapper provisionJobMapper, SubscriptionService subscriptionService) {
		this.tenantMapper = tenantMapper;
		this.userService = userService;
		this.membershipService = membershipService;
		this.auditService = auditService;
		this.provisionJobMapper = provisionJobMapper;
		this.subscriptionService = subscriptionService;
	}

	@Transactional(transactionManager = "platformTransactionManager")
	UUID register(String slug, String name, String ownerIdentifier, String ownerDisplayName, Boolean useExistingAccount, String schemaName,
			Consumer<UUID> afterRegistered) {
		Tenant tenant = new Tenant();
		tenant.setId(UUID.randomUUID());
		tenant.setSlug(slug);
		tenant.setName(name);
		tenant.setSchemaName(schemaName);
		tenant.setStatus(TenantStatus.PROVISIONING);
		tenantMapper.insert(tenant);

		// Sau khi giữ được slug mới tạo tài khoản: gửi hai lần cùng lúc thì lần sau báo trùng slug, không tạo gì thêm.
		User owner = findOrCreateOwner(tenant.getId(), ownerIdentifier, ownerDisplayName, useExistingAccount);
		membershipService.grant(tenant.getId(), owner.getId(), Set.of(TenantRole.OWNER));
		// Job tạo schema nằm trong cùng transaction với tenant: không có tenant PROVISIONING mồ côi thiếu job.
		provisionJobMapper.insertPending(UUID.randomUUID(), tenant.getId());
		auditService.record(AuditAction.TENANT_CREATED, tenant.getId(), tenant.getId(), null,
				TenantStatus.PROVISIONING.name(), null);
		// Mỗi tổ chức mới được dùng thử 30 ngày (cùng transaction nên không có tổ chức thiếu thuê bao).
		subscriptionService.startTrial(tenant.getId());
		afterRegistered.accept(tenant.getId());
		return tenant.getId();
	}

	// Admin API nên nói rõ lý do lỗi (khác với đăng nhập); không lộ gì cho người ngoài vì chỉ platform admin gọi được.
	private User findOrCreateOwner(UUID tenantId, String identifier, String displayName, Boolean useExistingAccount) {
		var existing = userService.findActiveByIdentifier(identifier);
		existing.ifPresent(account -> {
			if (!membershipService.listMyPlatformPermissions(account.getId()).isEmpty()) {
				throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Tài khoản nhân viên ClassOS không được làm chủ trung tâm.");
			}
			ExistingAccount.requireConfirmed(account, useExistingAccount);
		});
		return existing.orElseGet(() -> {
			if (displayName == null || displayName.isBlank()) {
				throw new ApiException(ErrorCode.RESOURCE_NOT_FOUND,
						"Chưa có tài khoản đang hoạt động với email hoặc số điện thoại này. Nhập tên chủ để tạo tài khoản mới.");
			}
			try {
				User created = userService.createAwaitingPassword(identifier, displayName);
				auditService.record(AuditAction.USER_CREATED, created.getId(), tenantId, null, null, null);
				return created;
			}
			catch (DuplicateKeyException ex) {
				throw new ApiException(ErrorCode.RESOURCE_CONFLICT,
						"Email hoặc số điện thoại này đã thuộc một tài khoản khác. Hãy thử lại hoặc kiểm tra tài khoản đó.");
			}
		});
	}

}
