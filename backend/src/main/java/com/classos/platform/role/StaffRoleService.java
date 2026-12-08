package com.classos.platform.role;

import java.util.ArrayList;
import java.util.Arrays;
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
import com.classos.audit.ReasonCode;
import com.classos.common.error.ApiException;
import com.classos.common.error.ErrorCode;
import com.classos.identity.access.Permission;
import com.classos.identity.access.PermissionRules;
import com.classos.identity.account.AccountControlService;
import com.classos.identity.account.PasswordLinkService;
import com.classos.identity.account.User;
import com.classos.identity.account.UserService;

/**
 * Bảng phân quyền của ClassOS. Chỉ người Toàn quyền gọi được ({@code platform.access.manage}, quyền này không tích được cho vai tự thêm),
 * nên không ai tự nâng quyền hay sửa vai của chính mình. Vai Toàn quyền không sửa ở đây.
 */
@Service
@Profile("!migrate-platform")
class StaffRoleService {

	static final int MAX_ROLES = 20;

	record Role(UUID id, String name, List<String> permissions, long version, int memberCount) {
	}

	record Staff(UUID userId, String displayName, String email, String phone, String status, boolean isFullAdmin, List<UUID> roleIds) {
	}

	record Overview(List<PermissionRules.Item> items, String basePermission, List<Role> roles, List<Staff> staff) {
	}

	/** {@code passwordLink} chỉ có khi vừa tạo tài khoản mới; token chỉ trả đúng một lần. */
	record Added(Overview overview, PasswordLinkService.IssuedLink passwordLink) {
	}

	private final StaffRoleMapper mapper;
	private final UserService userService;
	private final PasswordLinkService passwordLinkService;
	private final AccountControlService accountControl;
	private final AuditService auditService;

	StaffRoleService(StaffRoleMapper mapper, UserService userService, PasswordLinkService passwordLinkService,
			AccountControlService accountControl, AuditService auditService) {
		this.mapper = mapper;
		this.userService = userService;
		this.passwordLinkService = passwordLinkService;
		this.accountControl = accountControl;
		this.auditService = auditService;
	}

	@Transactional(readOnly = true, transactionManager = "platformTransactionManager")
	Overview overview() {
		List<Role> roles = mapper.findRoles().stream()
				.map(row -> new Role(row.id, row.name, mapper.findPermissions(row.id), row.version, row.memberCount))
				.toList();
		List<Staff> staff = mapper.findStaff().stream()
				.map(row -> new Staff(row.userId, row.displayName, row.email, row.phone, row.status, row.fullAdmin, ids(row.roleIds)))
				.toList();
		return new Overview(PermissionRules.platformItems(), PermissionRules.PLATFORM_BASE.code(), roles, staff);
	}

	/** Vai mới chỉ có quyền nền; tích thêm ở bảng. */
	@Transactional(transactionManager = "platformTransactionManager")
	Overview create(String name) {
		if (mapper.findRoles().size() >= MAX_ROLES) {
			throw conflict("Tối đa " + MAX_ROLES + " vai.");
		}
		UUID id = UUID.randomUUID();
		try {
			mapper.insertRole(id, name.strip());
		}
		catch (DuplicateKeyException e) {
			throw conflict("Đã có vai trùng tên.");
		}
		mapper.insertPermission(id, PermissionRules.PLATFORM_BASE.code());
		auditService.record(AuditAction.STAFF_ROLE_CREATED, id, null, null, null, null);
		return overview();
	}

	@Transactional(transactionManager = "platformTransactionManager")
	Overview save(List<StaffRoleRequests.RoleChange> changes) {
		for (StaffRoleRequests.RoleChange change : changes) {
			find(change.id());
			Set<String> target = PermissionRules.platformRole(change.permissions()).stream().map(Permission::code)
					.collect(Collectors.toCollection(TreeSet::new));
			Set<String> before = new TreeSet<>(mapper.findPermissions(change.id()));
			try {
				if (mapper.updateRole(change.id(), change.name().strip(), change.version()) == 0) {
					throw conflict("Bảng quyền đã được người khác thay đổi. Hãy tải lại rồi thử lại.");
				}
			}
			catch (DuplicateKeyException e) {
				throw conflict("Đã có vai trùng tên.");
			}
			mapper.deletePermissions(change.id());
			target.forEach(code -> mapper.insertPermission(change.id(), code));
			auditService.record(AuditAction.STAFF_ROLE_UPDATED, change.id(), null, null, difference(before, target), null);
		}
		return overview();
	}

	@Transactional(transactionManager = "platformTransactionManager")
	Overview delete(UUID roleId) {
		StaffRoleRow role = find(roleId);
		if (role.memberCount > 0) {
			throw conflict("Vai này đang gán cho " + role.memberCount + " người. Hãy đổi vai của họ trước.");
		}
		mapper.deletePermissions(roleId);
		mapper.deleteRole(roleId);
		auditService.record(AuditAction.STAFF_ROLE_DELETED, roleId, null, null, null, null);
		return overview();
	}

	/** Tạo tài khoản nếu chưa có. Tài khoản đang thuộc một trung tâm không nhận được: nhân viên ClassOS dùng tài khoản riêng. */
	@Transactional(transactionManager = "platformTransactionManager")
	Added add(String identifier, String displayName, Set<UUID> roleIds, UUID actorUserId) {
		var existing = userService.findActiveByIdentifier(identifier);
		if (existing.isPresent()) {
			StaffRow account = account(existing.get().getId());
			if (account.fullAdmin || account.roleIds != null) {
				throw conflict("Tài khoản này đã là nhân viên ClassOS.");
			}
			assign(account, roleIds);
			return new Added(overview(), null);
		}
		if (displayName == null || displayName.isBlank()) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "Chưa có tài khoản này. Nhập tên để tạo tài khoản mới.");
		}
		User user;
		try {
			user = userService.createAwaitingPassword(identifier, displayName);
		}
		catch (DuplicateKeyException e) {
			throw conflict("Email hoặc số điện thoại này đã thuộc một tài khoản khác.");
		}
		auditService.record(AuditAction.USER_CREATED, user.getId(), null, null, null, null);
		assign(account(user.getId()), roleIds);
		return new Added(overview(), passwordLinkService.issue(user.getId(), actorUserId));
	}

	@Transactional(transactionManager = "platformTransactionManager")
	Overview change(UUID userId, Set<UUID> roleIds) {
		StaffRow account = account(userId);
		if (!account.fullAdmin && account.roleIds == null) {
			throw new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy nhân viên.");
		}
		assign(account, roleIds);
		if (roleIds.isEmpty()) {
			accountControl.revokeSessions(userId, ReasonCode.OTHER);
		}
		return overview();
	}

	private void assign(StaffRow account, Set<UUID> roleIds) {
		if (account.fullAdmin) {
			throw conflict("Tài khoản này đã có toàn quyền. Gỡ toàn quyền ở màn Tài khoản trước.");
		}
		if (account.tenantCount > 0) {
			throw conflict("Tài khoản này đang thuộc một trung tâm. Hãy dùng email riêng cho nhân viên ClassOS.");
		}
		roleIds.forEach(this::find);
		mapper.deleteAssignments(account.userId);
		roleIds.forEach(roleId -> mapper.insertAssignment(account.userId, roleId));
		auditService.record(AuditAction.STAFF_ROLES_ASSIGNED, account.userId, null, join(ids(account.roleIds)), join(List.copyOf(roleIds)), null);
	}

	private StaffRoleRow find(UUID roleId) {
		return mapper.findRole(roleId).orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy vai."));
	}

	private StaffRow account(UUID userId) {
		return mapper.findAccount(userId).orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy tài khoản."));
	}

	private static List<UUID> ids(String joined) {
		return joined == null ? List.of() : Arrays.stream(joined.split(",")).map(UUID::fromString).toList();
	}

	private static String join(List<UUID> ids) {
		return ids.stream().map(UUID::toString).sorted().collect(Collectors.joining(","));
	}

	private static String difference(Set<String> before, Set<String> after) {
		List<String> parts = new ArrayList<>();
		after.stream().filter(code -> !before.contains(code)).forEach(code -> parts.add("+" + code));
		before.stream().filter(code -> !after.contains(code)).forEach(code -> parts.add("-" + code));
		return String.join(",", parts);
	}

	private static ApiException conflict(String message) {
		return new ApiException(ErrorCode.RESOURCE_CONFLICT, message);
	}

}
