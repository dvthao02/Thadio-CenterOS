package com.classos.platform.role;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Ghép danh mục role, quyền và ánh xạ giữa chúng thành một bảng. */
@Service
@Profile("!migrate-platform")
class RoleMatrixService {

	record Role(String code, String scope, String dataScope, List<String> permissions) {
	}

	record PermissionItem(String code, String scope) {
	}

	record Matrix(List<Role> roles, List<PermissionItem> permissions) {
	}

	private final RoleMatrixMapper mapper;

	RoleMatrixService(RoleMatrixMapper mapper) {
		this.mapper = mapper;
	}

	@Transactional(readOnly = true, transactionManager = "platformTransactionManager")
	Matrix matrix() {
		Map<String, List<String>> granted = mapper.grants().stream().collect(Collectors.groupingBy(
				grant -> grant.roleCode, Collectors.mapping(grant -> grant.permissionCode, Collectors.toList())));
		return new Matrix(
				mapper.roles().stream()
						.map(role -> new Role(role.code, role.scope, role.dataScope, granted.getOrDefault(role.code, List.of())))
						.toList(),
				mapper.permissions().stream().map(item -> new PermissionItem(item.code, item.scope)).toList());
	}

}
