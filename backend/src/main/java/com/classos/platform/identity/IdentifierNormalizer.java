package com.classos.platform.identity;

import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Chuẩn hóa định danh đăng nhập trước khi tra cứu hoặc lưu: email chữ thường, số điện thoại dạng E.164.
 * Cùng một quy tắc cho tạo tài khoản và đăng nhập để hai bên luôn khớp nhau.
 */
public final class IdentifierNormalizer {

	static final int EMAIL_MAX_LENGTH = 254;

	private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
	private static final Pattern VN_NATIONAL = Pattern.compile("^0[0-9]{9}$");
	private static final Pattern VN_INTERNATIONAL_NO_PLUS = Pattern.compile("^84[0-9]{9}$");
	private static final Pattern E164 = Pattern.compile("^\\+[1-9][0-9]{7,14}$");

	private IdentifierNormalizer() {
	}

	/** Trả email chữ thường nếu hợp lệ, ngược lại rỗng. */
	public static Optional<String> email(String raw) {
		if (raw == null) {
			return Optional.empty();
		}
		String value = raw.trim().toLowerCase(Locale.ROOT);
		if (value.length() > EMAIL_MAX_LENGTH || !EMAIL.matcher(value).matches()) {
			return Optional.empty();
		}
		return Optional.of(value);
	}

	/**
	 * Trả số điện thoại E.164 nếu hợp lệ. Hiểu số di động Việt Nam viết dạng {@code 0901234567},
	 * {@code 84901234567} hoặc {@code +84901234567}; số nước khác phải viết đủ dạng {@code +<mã quốc gia>...}.
	 */
	public static Optional<String> phone(String raw) {
		if (raw == null) {
			return Optional.empty();
		}
		String value = raw.trim().replaceAll("[\\s.\\-()]", "");
		if (VN_NATIONAL.matcher(value).matches()) {
			value = "+84" + value.substring(1);
		}
		else if (VN_INTERNATIONAL_NO_PLUS.matcher(value).matches()) {
			value = "+" + value;
		}
		return E164.matcher(value).matches() ? Optional.of(value) : Optional.empty();
	}

	/** Có ký tự '@' thì coi là email, ngược lại coi là số điện thoại. */
	public static boolean looksLikeEmail(String identifier) {
		return identifier != null && identifier.indexOf('@') >= 0;
	}

}
