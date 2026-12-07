package com.classos.identity.account;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** {@code identifier} là email hoặc số điện thoại. Giới hạn độ dài để không bắt server băm chuỗi khổng lồ. */
public record LoginRequest(
		@NotBlank @Size(max = 254) String identifier,
		@NotBlank @Size(max = 1024) String password,
		/** Mã TOTP 6 số hoặc mã khôi phục; chỉ cần khi tài khoản đã bật MFA. */
		@Size(max = 32) String mfaCode) {

	/** Không để mật khẩu lọt vào log khi ai đó in đối tượng này. */
	@Override
	public String toString() {
		return "LoginRequest[identifier=" + identifier + ", password=***, mfaCode=***]";
	}

}
