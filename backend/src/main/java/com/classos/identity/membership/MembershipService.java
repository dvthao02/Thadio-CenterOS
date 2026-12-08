package com.classos.identity.membership;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.classos.common.error.ApiException;
import com.classos.common.error.ErrorCode;
import com.classos.audit.AuditAction;
import com.classos.audit.AuditService;
import com.classos.identity.account.UserMapper;
import com.classos.identity.access.Permission;
import com.classos.tenancy.registry.TenantMapper;

/**
 * Cấp, đổi role và thu hồi membership. Chưa có API công khai riêng (TenantRegistrar gọi khi tạo tổ chức); mọi thay đổi ghi audit_events cùng transaction
 * và log có traceId. Quy tắc: không bao giờ bỏ OWNER cuối cùng của một tổ chức.
 */
@Service
@Profile("!migrate-platform")
public class MembershipService {

	private static final Logger log = LoggerFactory.getLogger(MembershipService.class);

	/** Một tổ chức của người dùng hiện tại: role và permission suy ra từ role. */
	public record MyMembership(UUID tenantId, String slug, List<String> roles, List<String> permissions) {
	}

	private final MembershipMapper membershipMapper;
	private final AccessMapper accessMapper;
	private final TenantMapper tenantMapper;
	private final UserMapper userMapper;
	private final AuditService auditService;
	private final Clock clock;

	MembershipService(MembershipMapper membershipMapper, AccessMapper accessMapper, TenantMapper tenantMapper,
			UserMapper userMapper, AuditService auditService, Clock clock) {
		this.membershipMapper = membershipMapper;
		this.accessMapper = accessMapper;
		this.tenantMapper = tenantMapper;
		this.userMapper = userMapper;
		this.auditService = auditService;
		this.clock = clock;
	}

	/** Cấp membership với các role. Đã là thành viên ACTIVE thì 409; từng bị thu hồi/tạm khóa thì kích hoạt lại với role mới. */
	@Transactional(transactionManager = "platformTransactionManager")
	public Membership grant(UUID tenantId, UUID userId, Set<TenantRole> roles) {
		requireRoles(roles);
		tenantMapper.findById(tenantId)
				.orElseThrow(() -> new ApiException(ErrorCode.TENANT_NOT_FOUND, "Không tìm thấy tổ chức."));
		userMapper.findById(userId)
				.orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy người dùng."));
		membershipMapper.lockByTenant(tenantId);

		Membership membership;
		Optional<Membership> existing = membershipMapper.findByTenantAndUser(tenantId, userId);
		if (existing.isPresent()) {
			membership = existing.get();
			if (membership.getStatus() == MembershipStatus.ACTIVE) {
				throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Người dùng đã là thành viên của tổ chức này.");
			}
			membershipMapper.updateStatus(membership.getId(), MembershipStatus.ACTIVE, OffsetDateTime.now(clock));
		}
		else {
			membership = new Membership();
			membership.setId(UUID.randomUUID());
			membership.setTenantId(tenantId);
			membership.setUserId(userId);
			membership.setStatus(MembershipStatus.ACTIVE);
			membershipMapper.insert(membership);
		}
		replaceRoleRows(membership.getId(), roles);
		auditService.record(AuditAction.MEMBERSHIP_GRANTED, membership.getId(), tenantId, null,
				String.join(",", sorted(roles)), null);
		log.info("Cấp membership: tenantId={} userId={} roles={}", tenantId, userId, sorted(roles));
		return membershipMapper.findByTenantAndUser(tenantId, userId).orElseThrow();
	}

	/** Thay toàn bộ role của một thành viên ACTIVE. Không được bỏ role OWNER của OWNER cuối cùng. */
	@Transactional(transactionManager = "platformTransactionManager")
	public void replaceRoles(UUID tenantId, UUID userId, Set<TenantRole> roles) {
		requireRoles(roles);
		membershipMapper.lockByTenant(tenantId);
		Membership membership = activeMembership(tenantId, userId);

		java.util.List<String> oldRoles = membershipMapper.findRoleCodes(membership.getId()).stream().sorted().toList();
		boolean isOwnerNow = oldRoles.contains(TenantRole.OWNER.name());
		if (isOwnerNow && !roles.contains(TenantRole.OWNER)) {
			requireAnotherOwner(tenantId, userId);
		}
		replaceRoleRows(membership.getId(), roles);
		auditService.record(AuditAction.MEMBERSHIP_ROLES_CHANGED, membership.getId(), tenantId,
				String.join(",", oldRoles), String.join(",", sorted(roles)), null);
		log.info("Đổi role: tenantId={} userId={} roles={}", tenantId, userId, sorted(roles));
	}

	/** Thu hồi membership (đổi trạng thái, giữ lịch sử). Thu hồi lần hai là no-op. Không được thu hồi OWNER cuối cùng. */
	@Transactional(transactionManager = "platformTransactionManager")
	public void revoke(UUID tenantId, UUID userId) {
		membershipMapper.lockByTenant(tenantId);
		Membership membership = membershipMapper.findByTenantAndUser(tenantId, userId)
				.orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy thành viên."));
		if (membership.getStatus() == MembershipStatus.REVOKED) {
			return;
		}
		if (membership.getStatus() == MembershipStatus.ACTIVE
				&& membershipMapper.findRoleCodes(membership.getId()).contains(TenantRole.OWNER.name())) {
			requireAnotherOwner(tenantId, userId);
		}
		membershipMapper.updateStatus(membership.getId(), MembershipStatus.REVOKED, OffsetDateTime.now(clock));
		auditService.record(AuditAction.MEMBERSHIP_REVOKED, membership.getId(), tenantId, membership.getStatus().name(),
				MembershipStatus.REVOKED.name(), null);
		log.info("Thu hồi membership: tenantId={} userId={}", tenantId, userId);
	}

	/** Thêm role OWNER, giữ nguyên các role khác; chưa là thành viên thì cấp mới. Đã là OWNER thì 409. */
	@Transactional(transactionManager = "platformTransactionManager")
	public void addOwner(UUID tenantId, UUID userId) {
		membershipMapper.lockByTenant(tenantId);
		Optional<Membership> existing = membershipMapper.findByTenantAndUser(tenantId, userId)
				.filter(membership -> membership.getStatus() == MembershipStatus.ACTIVE);
		if (existing.isEmpty()) {
			grant(tenantId, userId, Set.of(TenantRole.OWNER));
			return;
		}
		Set<TenantRole> roles = rolesOf(existing.get());
		if (!roles.add(TenantRole.OWNER)) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Người này đã là chủ của tổ chức.");
		}
		replaceRoles(tenantId, userId, roles);
	}

	/** Bỏ role OWNER; không còn role nào thì thu hồi membership. Không bao giờ bỏ chủ cuối cùng. */
	@Transactional(transactionManager = "platformTransactionManager")
	public void removeOwner(UUID tenantId, UUID userId) {
		membershipMapper.lockByTenant(tenantId);
		Set<TenantRole> roles = rolesOf(activeMembership(tenantId, userId));
		if (!roles.remove(TenantRole.OWNER)) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Người này không phải chủ của tổ chức.");
		}
		if (roles.isEmpty()) {
			revoke(tenantId, userId);
		}
		else {
			replaceRoles(tenantId, userId, roles);
		}
	}

	private Set<TenantRole> rolesOf(Membership membership) {
		return membershipMapper.findRoleCodes(membership.getId()).stream().map(TenantRole::valueOf)
				.collect(java.util.stream.Collectors.toCollection(() -> java.util.EnumSet.noneOf(TenantRole.class)));
	}

	/** Một thành viên của tổ chức (để Management Portal quản lý nhân sự). */
	public record Member(UUID userId, String displayName, String email, String phone, MembershipStatus status, List<TenantRole> roles) {
	}

	@Transactional(readOnly = true, transactionManager = "platformTransactionManager")
	public List<Member> listMembers(UUID tenantId) {
		return membershipMapper.findMembers(tenantId).stream()
				.map(row -> new Member(row.getUserId(), row.getDisplayName(), row.getEmail(), row.getPhone(), row.getStatus(),
						row.getRoles().isEmpty() ? List.of()
								: java.util.Arrays.stream(row.getRoles().split(",")).map(TenantRole::valueOf).toList()))
				.toList();
	}

	/** Các tổ chức đang hoạt động của người dùng, kèm role và permission (để frontend chọn tổ chức và ẩn/hiện chức năng). */
	@Transactional(readOnly = true, transactionManager = "platformTransactionManager")
	public List<MyMembership> listMine(UUID userId) {
		Map<String, Set<String>> permissionsByRole = new LinkedHashMap<>();
		for (RolePermissionRow row : accessMapper.findTenantRolePermissions()) {
			permissionsByRole.computeIfAbsent(row.getRoleCode(), key -> new TreeSet<>()).add(row.getPermissionCode());
		}

		Map<UUID, String> slugs = new LinkedHashMap<>();
		Map<UUID, List<String>> rolesByTenant = new LinkedHashMap<>();
		for (MyMembershipRow row : accessMapper.findMyMemberships(userId)) {
			slugs.putIfAbsent(row.getTenantId(), row.getSlug());
			rolesByTenant.computeIfAbsent(row.getTenantId(), key -> new ArrayList<>()).add(row.getRoleCode());
		}
		return rolesByTenant.entrySet().stream()
				.map(entry -> new MyMembership(
						entry.getKey(),
						slugs.get(entry.getKey()),
						entry.getValue(),
						entry.getValue().stream()
								.flatMap(role -> permissionsByRole.getOrDefault(role, Set.of()).stream())
								.distinct().sorted().toList()))
				.toList();
	}

	/** Mã permission platform của người dùng (rỗng nếu không phải quản trị platform); mã lạ chưa có trong enum bị bỏ qua. */
	@Transactional(readOnly = true, transactionManager = "platformTransactionManager")
	public List<String> listMyPlatformPermissions(UUID userId) {
		return accessMapper.findPlatformPermissionCodes(userId).stream()
				.filter(code -> Permission.fromCode(code).filter(Permission::isPlatform).isPresent())
				.sorted().toList();
	}

	private Membership activeMembership(UUID tenantId, UUID userId) {
		return membershipMapper.findByTenantAndUser(tenantId, userId)
				.filter(membership -> membership.getStatus() == MembershipStatus.ACTIVE)
				.orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy thành viên."));
	}

	private void requireAnotherOwner(UUID tenantId, UUID userId) {
		if (membershipMapper.countActiveOwnersExcluding(tenantId, userId) == 0) {
			throw new ApiException(ErrorCode.LAST_OWNER_REQUIRED, "Tổ chức phải còn ít nhất một chủ sở hữu.");
		}
	}

	private void replaceRoleRows(UUID membershipId, Set<TenantRole> roles) {
		membershipMapper.deleteRoles(membershipId);
		for (TenantRole role : roles) {
			membershipMapper.insertRole(membershipId, role.name());
		}
	}

	private static void requireRoles(Set<TenantRole> roles) {
		if (roles == null || roles.isEmpty()) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "Cần ít nhất một role.");
		}
	}

	private static List<String> sorted(Set<TenantRole> roles) {
		return roles.stream().map(Enum::name).sorted().collect(Collectors.toList());
	}

}
