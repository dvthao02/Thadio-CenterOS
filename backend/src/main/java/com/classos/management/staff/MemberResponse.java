package com.classos.management.staff;

import java.util.List;
import java.util.UUID;

import com.classos.identity.membership.MembershipService;

/** Thành viên của tổ chức; {@code teacherId}/{@code teacherName} có khi tài khoản đã gắn với hồ sơ giáo viên. */
public record MemberResponse(UUID userId, String displayName, String email, String phone, String status, List<String> roles,
		UUID teacherId, String teacherName, List<MembershipService.CustomRole> customRoles) {
}
