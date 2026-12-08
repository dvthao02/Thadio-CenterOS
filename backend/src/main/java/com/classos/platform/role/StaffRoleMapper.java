package com.classos.platform.role;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** Vai và nhân viên của ClassOS. SQL ở {@code mapper/platform/StaffRoleMapper.xml}. */
@Mapper
interface StaffRoleMapper {

	List<StaffRoleRow> findRoles();

	Optional<StaffRoleRow> findRole(@Param("id") UUID id);

	List<String> findPermissions(@Param("id") UUID id);

	int insertRole(@Param("id") UUID id, @Param("name") String name);

	int updateRole(@Param("id") UUID id, @Param("name") String name, @Param("version") long version);

	int insertPermission(@Param("id") UUID id, @Param("permissionCode") String permissionCode);

	int deletePermissions(@Param("id") UUID id);

	int deleteRole(@Param("id") UUID id);

	/** Mọi tài khoản đang có quyền vào Admin Portal. */
	List<StaffRow> findStaff();

	/** Một tài khoản, kể cả chưa là nhân viên. */
	Optional<StaffRow> findAccount(@Param("userId") UUID userId);

	int insertAssignment(@Param("userId") UUID userId, @Param("roleId") UUID roleId);

	int deleteAssignments(@Param("userId") UUID userId);

}
