package com.classos.management.staff;

import java.util.Set;
import java.util.UUID;

import com.classos.identity.membership.TenantRole;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

/** Thêm một tài khoản đã đăng ký (tìm theo email hoặc số điện thoại) vào tổ chức; {@code teacherId} gắn tài khoản với hồ sơ giáo viên (role TEACHER). */
public record AddMemberRequest(@NotBlank @Size(max = 254) String identifier, @NotEmpty Set<TenantRole> roles, UUID teacherId) {
}
