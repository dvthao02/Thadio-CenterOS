package com.classos.identity.membership;

import java.util.List;
import java.util.UUID;

/**
 * Một tổ chức của người dùng hiện tại. {@code permissions} chỉ để frontend ẩn/hiện chức năng;
 * backend vẫn kiểm tra quyền ở mọi request.
 */
public record MembershipResponse(UUID tenantId, String slug, String tenantName, List<String> roles, List<String> customRoles,
		List<String> permissions) {

	static MembershipResponse from(MembershipService.MyMembership membership) {
		return new MembershipResponse(membership.tenantId(), membership.slug(), membership.tenantName(), membership.roles(),
				membership.customRoles(), membership.permissions());
	}

}
