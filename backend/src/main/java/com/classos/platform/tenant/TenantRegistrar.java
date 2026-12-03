package com.classos.platform.tenant;

import java.util.Set;
import java.util.UUID;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.classos.tenancy.registry.TenantMapper;
import com.classos.tenancy.registry.TenantStatus;
import com.classos.tenancy.registry.Tenant;
import com.classos.common.error.ApiException;
import com.classos.common.error.ErrorCode;
import com.classos.audit.AuditAction;
import com.classos.audit.AuditService;
import com.classos.platform.identity.User;
import com.classos.platform.identity.UserService;
import com.classos.platform.membership.MembershipService;
import com.classos.platform.membership.TenantRole;
import com.classos.platform.provisioning.ProvisionJobMapper;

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

	TenantRegistrar(TenantMapper tenantMapper, UserService userService, MembershipService membershipService,
			AuditService auditService, ProvisionJobMapper provisionJobMapper) {
		this.tenantMapper = tenantMapper;
		this.userService = userService;
		this.membershipService = membershipService;
		this.auditService = auditService;
		this.provisionJobMapper = provisionJobMapper;
	}

	@Transactional(transactionManager = "platformTransactionManager")
	UUID register(String slug, String name, String ownerIdentifier, String schemaName) {
		// Admin API nên nói rõ lý do lỗi (khác với đăng nhập); không lộ gì cho người ngoài vì chỉ platform admin gọi được.
		User owner = userService.findActiveByIdentifier(ownerIdentifier)
				.orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_NOT_FOUND,
						"Không tìm thấy tài khoản chủ tổ chức. Tài khoản phải tồn tại và đang hoạt động."));

		Tenant tenant = new Tenant();
		tenant.setId(UUID.randomUUID());
		tenant.setSlug(slug);
		tenant.setName(name);
		tenant.setSchemaName(schemaName);
		tenant.setStatus(TenantStatus.PROVISIONING);
		tenantMapper.insert(tenant);

		membershipService.grant(tenant.getId(), owner.getId(), Set.of(TenantRole.OWNER));
		// Job tạo schema nằm trong cùng transaction với tenant: không có tenant PROVISIONING mồ côi thiếu job.
		provisionJobMapper.insertPending(UUID.randomUUID(), tenant.getId());
		auditService.record(AuditAction.TENANT_CREATED, tenant.getId(), tenant.getId(), null,
				TenantStatus.PROVISIONING.name(), null);
		return tenant.getId();
	}

}
