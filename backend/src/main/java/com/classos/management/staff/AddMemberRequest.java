package com.classos.management.staff;

import java.util.Set;
import java.util.UUID;

import com.classos.identity.membership.TenantRole;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Thêm nhân sự vào tổ chức; {@code identifier} là email hoặc số điện thoại. Tài khoản đã đăng ký thì chỉ gắn vào. Chưa có tài khoản thì phải gửi
 * {@code initialPassword} (OWNER trao riêng cho nhân sự, người đó đổi ngay sau khi đăng nhập) để tạo; {@code displayName} mặc định lấy tên hồ sơ giáo viên
 * hoặc chính định danh. {@code teacherId} gắn tài khoản với hồ sơ giáo viên (role TEACHER).
 */
public record AddMemberRequest(@NotBlank @Size(max = 254) String identifier, Set<TenantRole> roles, UUID teacherId,
		@Size(max = 100) String displayName, @Size(max = 72) String initialPassword, Set<UUID> customRoleIds) {

	public AddMemberRequest {
		roles = roles == null ? Set.of() : roles;
		customRoleIds = customRoleIds == null ? Set.of() : customRoleIds;
	}

	/** Không để mật khẩu khởi tạo lọt vào log khi ai đó in đối tượng này. */
	@Override
	public String toString() {
		return "AddMemberRequest[identifier=***, roles=" + roles + ", teacherId=" + teacherId + ", initialPassword=***]";
	}

}
