package com.classos.identity.membership;

import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.classos.common.error.ApiException;
import com.classos.common.error.ErrorCode;
import com.classos.tenancy.registry.TenantStatus;
import com.classos.identity.access.AccessContext;
import com.classos.identity.access.DataScope;
import com.classos.identity.access.Permission;

/**
 * Nguồn duy nhất quyết định quyền: membership + role + permission đều lấy từ DB ở mỗi request (không cache),
 * nên đổi role hoặc thu hồi có hiệu lực ngay. Mặc định từ chối.
 */
@Service
@Profile("!migrate-platform")
public class AccessService {

	private final AccessMapper accessMapper;

	AccessService(AccessMapper accessMapper) {
		this.accessMapper = accessMapper;
	}

	/**
	 * Thứ tự kiểm tra cố ý: membership trước, trạng thái tenant sau, để người ngoài không dò được trạng thái tenant.
	 * Tenant không tồn tại và "không phải thành viên" cho cùng một phản hồi 404.
	 *
	 * <p>{@code roles} và {@code permissions} là của mọi role; {@code dataScopes} chỉ lấy từ các role cấp {@code required}.
	 * Nhờ vậy một role rộng (ví dụ kế toán) không nới phạm vi cho quyền do role hẹp cấp (giáo viên điểm danh).
	 */
	@Transactional(readOnly = true, transactionManager = "platformTransactionManager")
	public AccessContext loadTenantAccess(UUID userId, UUID tenantId, Permission required) {
		TenantAccessRow membership = accessMapper.findActiveMembership(tenantId, userId)
				.orElseThrow(() -> new ApiException(ErrorCode.TENANT_NOT_FOUND, "Không tìm thấy tổ chức."));
		if (membership.getTenantStatus() != TenantStatus.ACTIVE) {
			throw new ApiException(ErrorCode.TENANT_UNAVAILABLE, "Tổ chức hiện không hoạt động.");
		}

		List<RoleScopeRow> roleScopes = accessMapper.findRoleScopes(membership.getMembershipId(), required.code());
		Set<String> roles = roleScopes.stream().map(RoleScopeRow::getRoleCode).collect(Collectors.toUnmodifiableSet());
		Set<DataScope> dataScopes = roleScopes.stream()
				.filter(RoleScopeRow::isGranting)
				.map(row -> DataScope.valueOf(row.getDataScope()))
				.collect(Collectors.toCollection(() -> EnumSet.noneOf(DataScope.class)));
		return new AccessContext(tenantId, userId, membership.getMembershipId(), roles,
				toPermissions(accessMapper.findPermissionCodes(membership.getMembershipId())),
				Set.copyOf(dataScopes));
	}

	@Transactional(readOnly = true, transactionManager = "platformTransactionManager")
	public boolean hasPlatformPermission(UUID userId, Permission permission) {
		return permission.isPlatform()
				&& toPermissions(accessMapper.findPlatformPermissionCodes(userId)).contains(permission);
	}

	private static Set<Permission> toPermissions(List<String> codes) {
		Set<Permission> permissions = new HashSet<>();
		// Mã lạ trong DB (chưa có trong enum) bị bỏ qua: mặc định từ chối.
		codes.forEach(code -> Permission.fromCode(code).ifPresent(permissions::add));
		return Set.copyOf(permissions);
	}

}
