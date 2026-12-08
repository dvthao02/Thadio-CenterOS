package com.classos.platform.tenant;

/**
 * Đổi chữ người dùng gõ thành các mẫu LIKE (đã vô hiệu ký tự đại diện). {@code slug} cho phép gõ không dấu
 * ("trung tam" khớp "trung-tam"); {@code digits} bỏ số 0 đầu để khớp cả dạng 09... lẫn +84...
 */
record TenantSearchTerms(String text, String slug, String digits) {

	static final int MAX_LENGTH = 100;
	private static final int MIN_DIGITS = 3;

	static final TenantSearchTerms NONE = new TenantSearchTerms(null, null, null);

	static TenantSearchTerms of(String raw) {
		String value = raw == null ? "" : raw.trim();
		if (value.isEmpty()) {
			return NONE;
		}
		String digits = null;
		if (value.matches("^[0-9+ .()-]+$")) {
			String only = value.replaceAll("[^0-9]", "").replaceFirst("^0", "");
			if (only.length() >= MIN_DIGITS) {
				digits = contains(only);
			}
		}
		return new TenantSearchTerms(contains(value), contains(value.replaceAll("\\s+", "-")), digits);
	}

	private static String contains(String value) {
		return "%" + value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
	}

}
