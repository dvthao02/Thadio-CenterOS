package com.classos.identity.membership;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** Truy vấn phục vụ kiểm quyền. SQL nằm ở {@code mapper/platform/AccessMapper.xml}. */
@Mapper
public interface AccessMapper {

	/** Membership ACTIVE của người dùng trong tenant; rỗng nếu không có (kể cả tenant không tồn tại). */
	Optional<TenantAccessRow> findActiveMembership(@Param("tenantId") UUID tenantId, @Param("userId") UUID userId);

	List<RoleScopeRow> findRoleScopes(@Param("membershipId") UUID membershipId, @Param("permissionCode") String permissionCode);

	List<String> findPermissionCodes(@Param("membershipId") UUID membershipId);

	List<String> findPlatformPermissionCodes(@Param("userId") UUID userId);

	/** Các (tổ chức, role) của người dùng, chỉ membership ACTIVE ở tenant ACTIVE. */
	List<MyMembershipRow> findMyMemberships(@Param("userId") UUID userId);

	/** Ánh xạ role → permission của mọi role tenant (bảng nhỏ, cố định). */
	List<RolePermissionRow> findTenantRolePermissions();

}
