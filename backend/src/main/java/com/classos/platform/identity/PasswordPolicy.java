package com.classos.platform.identity;

import java.nio.charset.StandardCharsets;

import com.classos.common.error.ApiException;
import com.classos.common.error.ErrorCode;

/**
 * Quy tắc mật khẩu khi tạo hoặc đổi: từ 8 ký tự và không quá 72 byte UTF-8 (giới hạn của bcrypt:
 * từ chối thay vì cắt âm thầm). Khi đăng nhập không áp dụng quy tắc này.
 */
public final class PasswordPolicy {

	public static final int MIN_LENGTH = 8;
	public static final int MAX_BYTES = 72;

	private PasswordPolicy() {
	}

	public static void validate(String password) {
		if (password == null || password.length() < MIN_LENGTH) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "Mật khẩu phải có ít nhất " + MIN_LENGTH + " ký tự.");
		}
		if (exceedsMaxBytes(password)) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "Mật khẩu quá dài (tối đa " + MAX_BYTES + " byte).");
		}
	}

	public static boolean exceedsMaxBytes(String password) {
		return password.getBytes(StandardCharsets.UTF_8).length > MAX_BYTES;
	}

}
