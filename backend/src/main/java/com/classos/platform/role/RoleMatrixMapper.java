package com.classos.platform.role;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;

/** Đọc danh mục role và quyền. SQL nằm ở {@code mapper/platform/RoleMatrixMapper.xml}. */
@Mapper
interface RoleMatrixMapper {

	List<RoleRow> roles();

	List<PermissionRow> permissions();

	List<GrantRow> grants();

}
