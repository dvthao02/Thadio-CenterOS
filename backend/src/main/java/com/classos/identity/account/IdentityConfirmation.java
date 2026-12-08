package com.classos.identity.account;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Người đang thao tác nhập lại mật khẩu (và mã xác thực hai lớp nếu đã bật) cho việc nhạy cảm. */
public record IdentityConfirmation(@NotBlank @Size(max = 200) String password, @Size(max = 32) String mfaCode) {

	@Override
	public String toString() {
		return "IdentityConfirmation[đã ẩn]";
	}

}
