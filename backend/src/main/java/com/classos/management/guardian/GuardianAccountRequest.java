package com.classos.management.guardian;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Cấp quyền Learning Portal cho người giám hộ. {@code identifier} là email hoặc số điện thoại. Nếu đã có tài khoản với định danh đó thì chỉ gắn vào;
 * nếu chưa có thì phải gửi {@code initialPassword} (nhân viên trao cho phụ huynh, phụ huynh đổi ngay sau khi đăng nhập) và tài khoản được tạo.
 */
public record GuardianAccountRequest(@NotBlank @Size(max = 254) String identifier, @Size(max = 100) String displayName,
		@Size(max = 72) String initialPassword) {

	/** Không để mật khẩu khởi tạo lọt vào log khi ai đó in đối tượng này. */
	@Override
	public String toString() {
		return "GuardianAccountRequest[identifier=***, initialPassword=***]";
	}

}
