package com.classos.identity.membership;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.context.annotation.Profile;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.classos.audit.AuditAction;
import com.classos.audit.AuditService;
import com.classos.common.error.ApiException;
import com.classos.common.error.ErrorCode;
import com.classos.identity.access.DataScope;
import com.classos.identity.access.Permission;
import com.classos.identity.access.PermissionRules;

/**
 * Bảng phân quyền của một trung tâm. Chỉ chủ trung tâm gọi được (kiểm ở controller); vai Chủ không đổi được nên chủ không tự khóa mình
 * và không cấp được quyền mình không có. Đổi quyền có hiệu lực ở request kế tiếp vì quyền không được lưu đệm.
 */
@Service
@Profile("!migrate-platform")
public class TenantRoleService {

	static final int MAX_CUSTOM_ROLES = 20;

	/** Vai có sẵn hiện trên bảng; vai Chủ chỉ để xem. */
	private static final List<TenantRole> SHOWN = List.of(TenantRole.OWNER, TenantRole.MANAGER, TenantRole.TEACHER, TenantRole.ACCOUNTANT);

	/** Một cột của bảng: {@code key} là mã vai có sẵn hoặc id vai tự thêm. */
	public record Role(String key, String name, boolean isSystem, boolean isLocked, String dataScope, List<String> permissions,
			List<String> defaultPermissions, long version, int memberCount) {
	}

	/** Bảng đầy đủ, kèm quyền tích được cho từng loại phạm vi. */
	public record Table(List<Role> roles, List<PermissionRules.Item> organizationItems, List<PermissionRules.Item> assignedClassItems) {
	}

	private final TenantRoleMapper mapper;
	private final MembershipMapper membershipMapper;
	private final AuditService auditService;

	TenantRoleService(TenantRoleMapper mapper, MembershipMapper membershipMapper, AuditService auditService) {
		this.mapper = mapper;
		this.membershipMapper = membershipMapper;
		this.auditService = auditService;
	}

	@Transactional(readOnly = true, transactionManager = "platformTransactionManager")
	public Table table(UUID tenantId) {
		List<RoleCodeRow> defaults = mapper.findDefaultPermissions();
		List<RoleCodeRow> changes = mapper.findChanges(tenantId);
		List<SystemRoleRow> system = mapper.findSystemRoles(tenantId);
		List<Role> roles = new ArrayList<>();
		for (TenantRole role : SHOWN) {
			SystemRoleRow row = system.stream().filter(item -> item.getRoleCode().equals(role.name())).findFirst().orElseThrow();
			Set<String> byDefault = permissionsOf(defaults, role);
			roles.add(new Role(role.name(), null, true, role == TenantRole.OWNER, row.getDataScope(),
					List.copyOf(applied(byDefault, changes, role)), List.copyOf(byDefault), row.getVersion(), row.getMemberCount()));
		}
		for (TenantRoleRow row : mapper.findRoles(tenantId)) {
			roles.add(toRole(row));
		}
		return new Table(roles, PermissionRules.tenantItems(DataScope.ORGANIZATION), PermissionRules.tenantItems(DataScope.ASSIGNED_CLASSES));
	}

	/** Đặt quyền của Quản lý, Giáo viên hoặc Kế toán trong trung tâm này; gửi đúng bộ mặc định nghĩa là khôi phục. */
	@Transactional(transactionManager = "platformTransactionManager")
	public Table changeSystemRole(UUID tenantId, TenantRole role, Set<String> requested, long version) {
		if (role != TenantRole.MANAGER && role != TenantRole.TEACHER && role != TenantRole.ACCOUNTANT) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "Vai này không đổi quyền được.");
		}
		DataScope scope = role == TenantRole.TEACHER ? DataScope.ASSIGNED_CLASSES : DataScope.ORGANIZATION;
		Set<String> target = codes(PermissionRules.tenantRole(requested, scope));
		membershipMapper.lockByTenant(tenantId);
		mapper.insertVersionIfAbsent(tenantId, role.name());
		if (mapper.bumpVersion(tenantId, role.name(), version) == 0) {
			throw changedByOther();
		}
		Set<String> byDefault = permissionsOf(mapper.findDefaultPermissions(), role);
		Set<String> before = applied(byDefault, mapper.findChanges(tenantId), role);
		mapper.deleteChanges(tenantId, role.name());
		for (String code : target) {
			if (!byDefault.contains(code)) {
				mapper.insertChange(tenantId, role.name(), code, true);
			}
		}
		for (String code : byDefault) {
			if (!target.contains(code)) {
				mapper.insertChange(tenantId, role.name(), code, false);
			}
		}
		if (!before.equals(target)) {
			auditService.record(AuditAction.TENANT_ROLE_PERMISSIONS_CHANGED, tenantId, tenantId, role.name(), difference(before, target), null);
		}
		return table(tenantId);
	}

	/** Vai mới chỉ có quyền nền; chủ tích thêm ở bảng. */
	@Transactional(transactionManager = "platformTransactionManager")
	public Table create(UUID tenantId, String name, DataScope scope) {
		if (scope != DataScope.ORGANIZATION && scope != DataScope.ASSIGNED_CLASSES) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "Phạm vi của vai không hợp lệ.");
		}
		membershipMapper.lockByTenant(tenantId);
		if (mapper.findRoles(tenantId).size() >= MAX_CUSTOM_ROLES) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Mỗi trung tâm tối đa " + MAX_CUSTOM_ROLES + " vai tự thêm.");
		}
		UUID id = UUID.randomUUID();
		try {
			mapper.insertRole(id, tenantId, name.strip(), scope.name());
		}
		catch (DuplicateKeyException e) {
			throw duplicateName();
		}
		mapper.insertRolePermission(id, PermissionRules.TENANT_BASE.code());
		auditService.record(AuditAction.TENANT_ROLE_CREATED, id, tenantId, null, scope.name(), null);
		return table(tenantId);
	}

	@Transactional(transactionManager = "platformTransactionManager")
	public Table update(UUID tenantId, UUID roleId, String name, Set<String> requested, long version) {
		membershipMapper.lockByTenant(tenantId);
		TenantRoleRow current = find(tenantId, roleId);
		Set<String> target = codes(PermissionRules.tenantRole(requested, DataScope.valueOf(current.getDataScope())));
		Set<String> before = new TreeSet<>(mapper.findRolePermissions(roleId));
		try {
			if (mapper.updateRole(tenantId, roleId, name.strip(), version) == 0) {
				throw changedByOther();
			}
		}
		catch (DuplicateKeyException e) {
			throw duplicateName();
		}
		mapper.deleteRolePermissions(roleId);
		target.forEach(code -> mapper.insertRolePermission(roleId, code));
		auditService.record(AuditAction.TENANT_ROLE_UPDATED, roleId, tenantId, null, difference(before, target), null);
		return table(tenantId);
	}

	/** Chỉ xóa được vai không còn gán cho thành viên đang hoạt động nào. */
	@Transactional(transactionManager = "platformTransactionManager")
	public Table delete(UUID tenantId, UUID roleId) {
		membershipMapper.lockByTenant(tenantId);
		TenantRoleRow current = find(tenantId, roleId);
		if (current.getMemberCount() > 0) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT,
					"Vai này đang gán cho " + current.getMemberCount() + " người. Hãy đổi vai của họ trước.");
		}
		mapper.deleteRoleAssignments(roleId);
		mapper.deleteRolePermissions(roleId);
		mapper.deleteRole(tenantId, roleId);
		auditService.record(AuditAction.TENANT_ROLE_DELETED, roleId, tenantId, current.getDataScope(), null, null);
		return table(tenantId);
	}

	private Role toRole(TenantRoleRow row) {
		return new Role(row.getId().toString(), row.getName(), false, false, row.getDataScope(),
				mapper.findRolePermissions(row.getId()), List.of(), row.getVersion(), row.getMemberCount());
	}

	private TenantRoleRow find(UUID tenantId, UUID roleId) {
		return mapper.findRole(tenantId, roleId).orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy vai."));
	}

	private static Set<String> permissionsOf(List<RoleCodeRow> rows, TenantRole role) {
		return rows.stream().filter(row -> row.getRoleCode().equals(role.name())).map(RoleCodeRow::getPermissionCode)
				.collect(Collectors.toCollection(TreeSet::new));
	}

	private static Set<String> applied(Set<String> byDefault, List<RoleCodeRow> changes, TenantRole role) {
		Set<String> result = new TreeSet<>(byDefault);
		changes.stream().filter(row -> row.getRoleCode().equals(role.name())).forEach(row -> {
			if (row.isGranted()) {
				result.add(row.getPermissionCode());
			}
			else {
				result.remove(row.getPermissionCode());
			}
		});
		return result;
	}

	private static Set<String> codes(Set<Permission> permissions) {
		return permissions.stream().map(Permission::code).collect(Collectors.toCollection(TreeSet::new));
	}

	/** Dạng {@code +them,-bo} cho audit: chỉ mã quyền. */
	private static String difference(Set<String> before, Set<String> after) {
		List<String> parts = new ArrayList<>();
		after.stream().filter(code -> !before.contains(code)).forEach(code -> parts.add("+" + code));
		before.stream().filter(code -> !after.contains(code)).forEach(code -> parts.add("-" + code));
		return String.join(",", parts);
	}

	private static ApiException changedByOther() {
		return new ApiException(ErrorCode.RESOURCE_CONFLICT, "Bảng quyền đã được người khác thay đổi. Hãy tải lại rồi thử lại.");
	}

	private static ApiException duplicateName() {
		return new ApiException(ErrorCode.RESOURCE_CONFLICT, "Đã có vai trùng tên.");
	}

}
