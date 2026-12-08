package com.classos.identity.membership;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** Phân quyền trong một trung tâm: chỗ khác mặc định của vai có sẵn và vai tự thêm. SQL ở {@code mapper/platform/TenantRoleMapper.xml}. */
@Mapper
public interface TenantRoleMapper {

	/** Quyền mặc định của các vai có sẵn dùng trong cổng quản lý. */
	List<RoleCodeRow> findDefaultPermissions();

	/** Chỗ trung tâm này đã đổi so với mặc định. */
	List<RoleCodeRow> findChanges(@Param("tenantId") UUID tenantId);

	/** Số phiên bản và số thành viên đang hoạt động của từng vai có sẵn. */
	List<SystemRoleRow> findSystemRoles(@Param("tenantId") UUID tenantId);

	int insertVersionIfAbsent(@Param("tenantId") UUID tenantId, @Param("roleCode") String roleCode);

	int bumpVersion(@Param("tenantId") UUID tenantId, @Param("roleCode") String roleCode, @Param("version") long version);

	int deleteChanges(@Param("tenantId") UUID tenantId, @Param("roleCode") String roleCode);

	int insertChange(@Param("tenantId") UUID tenantId, @Param("roleCode") String roleCode, @Param("permissionCode") String permissionCode,
			@Param("granted") boolean granted);

	List<TenantRoleRow> findRoles(@Param("tenantId") UUID tenantId);

	Optional<TenantRoleRow> findRole(@Param("tenantId") UUID tenantId, @Param("roleId") UUID roleId);

	List<String> findRolePermissions(@Param("roleId") UUID roleId);

	int insertRole(@Param("id") UUID id, @Param("tenantId") UUID tenantId, @Param("name") String name, @Param("dataScope") String dataScope);

	int updateRole(@Param("tenantId") UUID tenantId, @Param("roleId") UUID roleId, @Param("name") String name, @Param("version") long version);

	int insertRolePermission(@Param("roleId") UUID roleId, @Param("permissionCode") String permissionCode);

	int deleteRolePermissions(@Param("roleId") UUID roleId);

	/** Dòng gán còn sót của thành viên đã thu hồi. */
	int deleteRoleAssignments(@Param("roleId") UUID roleId);

	int deleteRole(@Param("tenantId") UUID tenantId, @Param("roleId") UUID roleId);

}
