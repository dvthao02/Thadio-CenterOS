package com.classos.identity.membership;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** Truy vấn ghi {@code platform.memberships} và {@code membership_roles}. SQL ở {@code mapper/platform/MembershipMapper.xml}. */
@Mapper
public interface MembershipMapper {

	Optional<Membership> findByTenantAndUser(@Param("tenantId") UUID tenantId, @Param("userId") UUID userId);

	int insert(Membership membership);

	int updateStatus(@Param("id") UUID id, @Param("status") MembershipStatus status,
			@Param("updatedAt") OffsetDateTime updatedAt);

	/** Khóa mọi membership của tenant (theo thứ tự id) để các thay đổi OWNER đồng thời phải xếp hàng. */
	List<UUID> lockByTenant(@Param("tenantId") UUID tenantId);

	/** Số OWNER đang ACTIVE của tenant, không tính người dùng {@code excludedUserId}. */
	int countActiveOwnersExcluding(@Param("tenantId") UUID tenantId, @Param("excludedUserId") UUID excludedUserId);

	/** Các chủ đang hoạt động (membership ACTIVE có role OWNER) của tổ chức. */
	List<OwnerRow> findActiveOwners(@Param("tenantId") UUID tenantId);

	/** Mọi thành viên (mọi trạng thái) của tổ chức kèm thông tin tài khoản và role. */
	List<MemberRow> findMembers(@Param("tenantId") UUID tenantId);

	List<String> findRoleCodes(@Param("membershipId") UUID membershipId);

	int insertRole(@Param("membershipId") UUID membershipId, @Param("roleCode") String roleCode);

	int deleteRoles(@Param("membershipId") UUID membershipId);

	/** Vai tự thêm đang gán cho thành viên của tổ chức. */
	List<MemberCustomRoleRow> findMemberCustomRoles(@Param("tenantId") UUID tenantId);

	List<UUID> findCustomRoleIds(@Param("membershipId") UUID membershipId);

	int insertCustomRole(@Param("membershipId") UUID membershipId, @Param("tenantId") UUID tenantId, @Param("roleId") UUID roleId);

	int deleteCustomRoles(@Param("membershipId") UUID membershipId);

}
