package com.classos.management.shared;

import com.classos.common.error.ApiException;
import com.classos.common.error.ErrorCode;

/** Chuẩn hóa từ khóa tìm kiếm cho {@code ILIKE ... ESCAPE '\'}: ký tự đại diện của người dùng bị vô hiệu, độ dài có giới hạn. */
public final class SearchText {

	private static final int MAX_LENGTH = 100;

	private SearchText() {
	}

	/** Trả mẫu {@code %từ khóa%} đã escape, hoặc null nếu không có từ khóa. */
	public static String toLikePattern(String query) {
		if (query == null || query.isBlank()) {
			return null;
		}
		String trimmed = query.strip();
		if (trimmed.length() > MAX_LENGTH) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "Từ khóa tìm kiếm quá dài (tối đa " + MAX_LENGTH + " ký tự).");
		}
		return "%" + trimmed.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
	}

}
