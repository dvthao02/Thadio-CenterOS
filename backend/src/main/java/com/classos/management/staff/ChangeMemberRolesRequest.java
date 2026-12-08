package com.classos.management.staff;

import java.util.Set;
import java.util.UUID;

import com.classos.identity.membership.TenantRole;

/** Bộ vai mới của một thành viên: vai có sẵn và vai tự thêm, phải còn ít nhất một. */
public record ChangeMemberRolesRequest(Set<TenantRole> roles, Set<UUID> customRoleIds) {

	public ChangeMemberRolesRequest {
		roles = roles == null ? Set.of() : roles;
		customRoleIds = customRoleIds == null ? Set.of() : customRoleIds;
	}

}
