package com.classos.platform.tenant;

import java.util.Set;
import java.util.regex.Pattern;

import com.classos.common.error.ApiException;
import com.classos.common.error.ErrorCode;

/**
 * Quy tắc slug của tổ chức. Định dạng khớp ràng buộc {@code ck_tenants_slug_format}. Slug sau này có thể
 * nằm trong địa chỉ nên các tên hệ thống bị giữ chỗ. Slug bất biến sau khi tạo.
 */
public final class SlugPolicy {

	public static final int MAX_LENGTH = 63;

	static final Set<String> RESERVED = Set.of(
			"admin", "app", "parent", "api", "www", "platform", "classos", "static", "assets",
			"mail", "support", "help", "docs", "status", "login", "auth", "root", "system", "test");

	private static final Pattern FORMAT = Pattern.compile("^[a-z0-9]+(-[a-z0-9]+)*$");

	private SlugPolicy() {
	}

	/** Trả slug đã chuẩn hóa (cắt khoảng trắng, chữ thường) hoặc ném 400 nếu sai quy tắc. */
	public static String normalizeAndValidate(String raw) {
		String slug = raw == null ? "" : raw.trim().toLowerCase(java.util.Locale.ROOT);
		if (slug.isEmpty() || slug.length() > MAX_LENGTH || !FORMAT.matcher(slug).matches()) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED,
					"Slug chỉ gồm chữ thường không dấu, số và dấu gạch ngang giữa các từ, tối đa " + MAX_LENGTH + " ký tự.");
		}
		if (RESERVED.contains(slug)) {
			throw new ApiException(ErrorCode.SLUG_UNAVAILABLE, "Slug này không được phép sử dụng.");
		}
		return slug;
	}

}
