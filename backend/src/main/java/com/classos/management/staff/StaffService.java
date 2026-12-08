package com.classos.management.staff;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import com.classos.common.error.ApiException;
import com.classos.common.error.ErrorCode;
import com.classos.identity.account.IdentifierNormalizer;
import com.classos.identity.account.User;
import com.classos.identity.account.UserService;
import com.classos.identity.membership.MembershipService;
import com.classos.identity.membership.MembershipService.Member;
import com.classos.identity.membership.MembershipStatus;
import com.classos.identity.membership.TenantRole;
import com.classos.identity.membership.TenantRoleService;
import com.classos.identity.access.DataScope;

/**
 * Nhân sự của tổ chức do OWNER quản lý: thêm tài khoản đã đăng ký với role, đổi role, thu hồi, gắn tài khoản với hồ sơ giáo viên.
 * Membership nằm ở schema platform (pool platform), liên kết giáo viên nằm ở schema tenant (pool tenant): hai transaction riêng, nên
 * thứ tự là kiểm tra điều kiện → cấp membership → gắn hồ sơ, và nếu bước gắn thua cuộc đua thì thu hồi membership vừa cấp.
 * Cổng Management không cấp được role GUARDIAN (người giám hộ vào qua luồng Learning Portal).
 */
@Service
@Profile("!migrate-platform")
@ConditionalOnProperty(prefix = "classos.tenancy", name = "enabled", havingValue = "true", matchIfMissing = true)
public class StaffService {

	private static final Logger log = LoggerFactory.getLogger(StaffService.class);

	private final MembershipService membershipService;
	private final UserService userService;
	private final StaffLinkService linkService;
	private final TenantRoleService tenantRoleService;

	private static final String TEACHING_ROLE_REQUIRED = "Chỉ gắn hồ sơ giáo viên cho tài khoản có vai dạy lớp được giao.";

	StaffService(MembershipService membershipService, UserService userService, StaffLinkService linkService, TenantRoleService tenantRoleService) {
		this.tenantRoleService = tenantRoleService;
		this.membershipService = membershipService;
		this.userService = userService;
		this.linkService = linkService;
	}

	public List<MemberResponse> list(UUID tenantId) {
		Map<UUID, TeacherLink> linked = linkedByUser();
		return membershipService.listMembers(tenantId).stream().map(member -> toResponse(member, linked.get(member.userId()))).toList();
	}

	public MemberResponse add(UUID tenantId, AddMemberRequest request) {
		Set<TenantRole> roles = request.roles();
		requireManagementRoles(roles, request.customRoleIds());
		if (request.teacherId() != null && !teaches(tenantId, roles, request.customRoleIds())) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, TEACHING_ROLE_REQUIRED);
		}
		String identifier = request.identifier().strip();
		User user = userService.findActiveByIdentifier(identifier).orElse(null);
		boolean created = false;
		if (user == null) {
			if (request.initialPassword() == null || request.initialPassword().isBlank()) {
				throw new ApiException(ErrorCode.RESOURCE_NOT_FOUND,
						"Chưa có tài khoản với email/số điện thoại này. Gửi kèm initialPassword để tạo tài khoản mới.");
			}
			if (request.teacherId() != null) {
				// Kiểm tra hồ sơ giáo viên TRƯỚC khi tạo tài khoản để không để lại tài khoản mồ côi khi hồ sơ không gắn được.
				linkService.requireLinkable(request.teacherId(), null);
			}
			boolean email = IdentifierNormalizer.looksLikeEmail(identifier);
			String name = request.displayName() != null && !request.displayName().isBlank() ? request.displayName().strip() : identifier;
			try {
				user = userService.createUser(email ? identifier : null, email ? null : identifier, name, request.initialPassword());
			}
			catch (DuplicateKeyException e) {
				throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Email/số điện thoại này vừa được đăng ký bởi yêu cầu khác. Hãy thử lại.");
			}
			created = true;
		}
		if (request.teacherId() != null) {
			linkService.requireLinkable(request.teacherId(), user.getId());
		}
		membershipService.grant(tenantId, user.getId(), roles, request.customRoleIds());
		if (request.teacherId() != null) {
			linkOrRollback(tenantId, user.getId(), request.teacherId());
		}
		log.info("Thêm nhân sự: tenantId={} userId={} roles={} teacherId={} newAccount={}", tenantId, user.getId(), roles, request.teacherId(), created);
		return get(tenantId, user.getId());
	}

	public MemberResponse changeRoles(UUID tenantId, UUID userId, Set<TenantRole> roles, Set<UUID> customRoleIds) {
		requireManagementRoles(roles, customRoleIds);
		membershipService.replaceRoles(tenantId, userId, roles, customRoleIds);
		return get(tenantId, userId);
	}

	public MemberResponse revoke(UUID tenantId, UUID userId) {
		membershipService.revoke(tenantId, userId);
		return get(tenantId, userId);
	}

	/** Gắn tài khoản của một thành viên đang hoạt động với hồ sơ giáo viên, hoặc gỡ liên kết khi {@code teacherId} là null. */
	public MemberResponse linkTeacher(UUID tenantId, UUID userId, UUID teacherId) {
		Member member = find(tenantId, userId);
		if (member.status() != MembershipStatus.ACTIVE) {
			throw notFound();
		}
		if (teacherId == null) {
			linkService.unlink(userId);
		}
		else {
			if (!member.roles().contains(TenantRole.TEACHER)
					&& member.customRoles().stream().noneMatch(role -> DataScope.ASSIGNED_CLASSES.name().equals(role.dataScope()))) {
				throw new ApiException(ErrorCode.VALIDATION_FAILED, TEACHING_ROLE_REQUIRED);
			}
			linkService.requireLinkable(teacherId, userId);
			boolean linked;
			try {
				linked = linkService.link(teacherId, userId);
			}
			catch (DuplicateKeyException e) {
				linked = false;
			}
			if (!linked) {
				throw linkConflict();
			}
		}
		return get(tenantId, userId);
	}

	private void linkOrRollback(UUID tenantId, UUID userId, UUID teacherId) {
		boolean linked;
		try {
			linked = linkService.link(teacherId, userId);
		}
		catch (DuplicateKeyException e) {
			linked = false;
		}
		if (!linked) {
			membershipService.revoke(tenantId, userId);
			log.warn("Gắn hồ sơ giáo viên thất bại sau khi cấp membership, đã thu hồi: tenantId={} userId={}", tenantId, userId);
			throw linkConflict();
		}
	}

	private MemberResponse get(UUID tenantId, UUID userId) {
		Member member = find(tenantId, userId);
		return toResponse(member, linkedByUser().get(userId));
	}

	private Member find(UUID tenantId, UUID userId) {
		return membershipService.listMembers(tenantId).stream().filter(member -> member.userId().equals(userId)).findFirst()
				.orElseThrow(StaffService::notFound);
	}

	private Map<UUID, TeacherLink> linkedByUser() {
		return linkService.findLinked().stream().collect(Collectors.toMap(TeacherLink::getUserId, link -> link, (a, b) -> a));
	}

	private static MemberResponse toResponse(Member member, TeacherLink link) {
		return new MemberResponse(member.userId(), member.displayName(), member.email(), member.phone(), member.status().name(),
				member.roles().stream().map(Enum::name).toList(), link == null ? null : link.getId(), link == null ? null : link.getFullName(),
				member.customRoles());
	}

	/** Vai dạy lớp được giao: Giáo viên hoặc vai tự thêm cùng phạm vi. */
	private boolean teaches(UUID tenantId, Set<TenantRole> roles, Set<UUID> customRoleIds) {
		return roles.contains(TenantRole.TEACHER) || (!customRoleIds.isEmpty() && tenantRoleService.table(tenantId).roles().stream()
				.anyMatch(role -> DataScope.ASSIGNED_CLASSES.name().equals(role.dataScope()) && !role.isSystem()
						&& customRoleIds.contains(UUID.fromString(role.key()))));
	}

	private static void requireManagementRoles(Set<TenantRole> roles, Set<UUID> customRoleIds) {
		if (roles.isEmpty() && customRoleIds.isEmpty()) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "Cần ít nhất một role.");
		}
		if (roles.contains(TenantRole.GUARDIAN)) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "Role GUARDIAN không cấp được ở cổng quản lý.");
		}
	}

	private static ApiException notFound() {
		return new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy thành viên.");
	}

	private static ApiException linkConflict() {
		return new ApiException(ErrorCode.RESOURCE_CONFLICT, "Không gắn được hồ sơ giáo viên: hồ sơ hoặc tài khoản vừa được gắn ở nơi khác.");
	}

}
