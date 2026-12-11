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

	/** Một tổ chức của người dùng hiện tại: vai có sẵn, tên vai tự thêm và quyền hiệu lực. */
	public record MyMembership(UUID tenantId, String slug, String tenantName, List<String> roles, List<String> customRoles,
			List<String> permissions) {
	}

	private final MembershipMapper membershipMapper;
	private final AccessMapper accessMapper;
	private final TenantRoleMapper tenantRoleMapper;
	private final TenantMapper tenantMapper;
	private final UserMapper userMapper;
	private final AuditService auditService;
	private final Clock clock;

	MembershipService(MembershipMapper membershipMapper, AccessMapper accessMapper, TenantRoleMapper tenantRoleMapper, TenantMapper tenantMapper,
			UserMapper userMapper, AuditService auditService, Clock clock) {
		this.membershipMapper = membershipMapper;
		this.accessMapper = accessMapper;
		this.tenantRoleMapper = tenantRoleMapper;
		this.tenantMapper = tenantMapper;
		this.userMapper = userMapper;
		this.auditService = auditService;
		this.clock = clock;
	}

	/** Cấp membership với các role. Đã là thành viên ACTIVE thì 409; từng bị thu hồi/tạm khóa thì kích hoạt lại với role mới. */
	@Transactional(transactionManager = "platformTransactionManager")
	public Membership grant(UUID tenantId, UUID userId, Set<TenantRole> roles) {
		return grant(tenantId, userId, roles, Set.of());
	}

	/** Như trên, kèm các vai tự thêm của tổ chức. */
	@Transactional(transactionManager = "platformTransactionManager")
	public Membership grant(UUID tenantId, UUID userId, Set<TenantRole> roles, Set<UUID> customRoleIds) {
		requireRoles(roles, customRoleIds);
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
		requireCustomRoles(tenantId, customRoleIds);
		replaceRoleRows(tenantId, membership.getId(), roles, customRoleIds);
		auditService.record(AuditAction.MEMBERSHIP_GRANTED, membership.getId(), tenantId, null,
				describe(sorted(roles), customRoleIds), null);
		log.info("Cấp membership: tenantId={} userId={} roles={}", tenantId, userId, sorted(roles));
		return membershipMapper.findByTenantAndUser(tenantId, userId).orElseThrow();
	}

	/** Thay các vai có sẵn của một thành viên ACTIVE, giữ nguyên vai tự thêm. Không được bỏ role OWNER của OWNER cuối cùng. */
	@Transactional(transactionManager = "platformTransactionManager")
	public void replaceRoles(UUID tenantId, UUID userId, Set<TenantRole> roles) {
		membershipMapper.lockByTenant(tenantId);
		replaceRoles(tenantId, userId, roles, customRoleIdsOf(activeMembership(tenantId, userId)));
	}

	/** Thay toàn bộ vai của một thành viên ACTIVE. */
	@Transactional(transactionManager = "platformTransactionManager")
	public void replaceRoles(UUID tenantId, UUID userId, Set<TenantRole> roles, Set<UUID> customRoleIds) {
		requireRoles(roles, customRoleIds);
		membershipMapper.lockByTenant(tenantId);
		Membership membership = activeMembership(tenantId, userId);
		requireCustomRoles(tenantId, customRoleIds);
		Set<UUID> oldCustom = customRoleIdsOf(membership);

		java.util.List<String> oldRoles = membershipMapper.findRoleCodes(membership.getId()).stream().sorted().toList();
		boolean isOwnerNow = oldRoles.contains(TenantRole.OWNER.name());
		if (isOwnerNow && !roles.contains(TenantRole.OWNER)) {
			requireAnotherOwner(tenantId, userId);
		}
		replaceRoleRows(tenantId, membership.getId(), roles, customRoleIds);
		auditService.record(AuditAction.MEMBERSHIP_ROLES_CHANGED, membership.getId(), tenantId,
				describe(oldRoles, oldCustom), describe(sorted(roles), customRoleIds), null);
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
		Membership membership = activeMembership(tenantId, userId);
		Set<TenantRole> roles = rolesOf(membership);
		if (!roles.remove(TenantRole.OWNER)) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Người này không phải chủ của tổ chức.");
		}
		if (roles.isEmpty() && customRoleIdsOf(membership).isEmpty()) {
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

	/** Vai tự thêm của một thành viên; {@code dataScope} là phạm vi dữ liệu của vai đó. */
	public record CustomRole(UUID id, String name, String dataScope) {
	}

	/** Một thành viên của tổ chức (để Management Portal quản lý nhân sự). */
	public record Member(UUID userId, String displayName, String email, String phone, MembershipStatus status, List<TenantRole> roles,
			List<CustomRole> customRoles) {
	}

	@Transactional(readOnly = true, transactionManager = "platformTransactionManager")
	public List<Member> listMembers(UUID tenantId) {
		Map<UUID, List<CustomRole>> custom = membershipMapper.findMemberCustomRoles(tenantId).stream()
				.collect(Collectors.groupingBy(MemberCustomRoleRow::getUserId,
						Collectors.mapping(row -> new CustomRole(row.getRoleId(), row.getName(), row.getDataScope()), Collectors.toList())));
		return membershipMapper.findMembers(tenantId).stream()
				.map(row -> new Member(row.getUserId(), row.getDisplayName(), row.getEmail(), row.getPhone(), row.getStatus(),
						row.getRoles().isEmpty() ? List.of()
								: java.util.Arrays.stream(row.getRoles().split(",")).map(TenantRole::valueOf).toList(),
						custom.getOrDefault(row.getUserId(), List.of())))
				.toList();
	}

	/** Các tổ chức đang hoạt động của người dùng, kèm role và permission (để frontend chọn tổ chức và ẩn/hiện chức năng). */
	@Transactional(readOnly = true, transactionManager = "platformTransactionManager")
	public List<MyMembership> listMine(UUID userId) {
		Map<UUID, String> slugs = new LinkedHashMap<>();
		Map<UUID, String> names = new LinkedHashMap<>();
		Map<UUID, List<String>> roles = new LinkedHashMap<>();
		Map<UUID, List<String>> customRoles = new LinkedHashMap<>();
		for (MyMembershipRow row : accessMapper.findMyMemberships(userId)) {
			slugs.putIfAbsent(row.getTenantId(), row.getSlug());
			names.putIfAbsent(row.getTenantId(), row.getTenantName());
			if (row.getRoleCode() != null) {
				roles.computeIfAbsent(row.getTenantId(), key -> new ArrayList<>()).add(row.getRoleCode());
			}
			else {
				customRoles.computeIfAbsent(row.getTenantId(), key -> new ArrayList<>()).add(row.getCustomRoleName());
			}
		}
		Map<UUID, Set<String>> permissions = new LinkedHashMap<>();
		for (MyPermissionRow row : accessMapper.findMyPermissions(userId)) {
			permissions.computeIfAbsent(row.getTenantId(), key -> new TreeSet<>()).add(row.getPermissionCode());
		}
		return slugs.entrySet().stream()
				.map(entry -> new MyMembership(entry.getKey(), entry.getValue(), names.get(entry.getKey()),
						roles.getOrDefault(entry.getKey(), List.of()),
						customRoles.getOrDefault(entry.getKey(), List.of()),
						List.copyOf(permissions.getOrDefault(entry.getKey(), Set.of()))))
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

	private void replaceRoleRows(UUID tenantId, UUID membershipId, Set<TenantRole> roles, Set<UUID> customRoleIds) {
		membershipMapper.deleteRoles(membershipId);
		for (TenantRole role : roles) {
			membershipMapper.insertRole(membershipId, role.name());
		}
		membershipMapper.deleteCustomRoles(membershipId);
		for (UUID roleId : customRoleIds) {
			membershipMapper.insertCustomRole(membershipId, tenantId, roleId);
		}
	}

	private Set<UUID> customRoleIdsOf(Membership membership) {
		return Set.copyOf(membershipMapper.findCustomRoleIds(membership.getId()));
	}

	private void requireCustomRoles(UUID tenantId, Set<UUID> customRoleIds) {
		for (UUID roleId : customRoleIds) {
			if (tenantRoleMapper.findRole(tenantId, roleId).isEmpty()) {
				throw new ApiException(ErrorCode.VALIDATION_FAILED, "Vai không tồn tại trong tổ chức này.");
			}
		}
	}

	private static void requireRoles(Set<TenantRole> roles, Set<UUID> customRoleIds) {
		if (roles == null || customRoleIds == null || (roles.isEmpty() && customRoleIds.isEmpty())) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "Cần ít nhất một role.");
		}
	}

	private static String describe(List<String> roles, Set<UUID> customRoleIds) {
		return java.util.stream.Stream.concat(roles.stream(), customRoleIds.stream().map(id -> "CUSTOM:" + id).sorted())
				.collect(Collectors.joining(","));
	}

	private static List<String> sorted(Set<TenantRole> roles) {
		return roles.stream().map(Enum::name).sorted().collect(Collectors.toList());
	}

}
