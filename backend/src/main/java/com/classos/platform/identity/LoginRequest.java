package com.classos.platform.identity;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** {@code identifier} là email hoặc số điện thoại. Giới hạn độ dài để không bắt server băm chuỗi khổng lồ. */
public record LoginRequest(
		@NotBlank @Size(max = 254) String identifier,
		@NotBlank @Size(max = 1024) String password) {

	/** Không để mật khẩu lọt vào log khi ai đó in đối tượng này. */
	@Override
	public String toString() {
		return "LoginRequest[identifier=" + identifier + ", password=***]";
	}

}
