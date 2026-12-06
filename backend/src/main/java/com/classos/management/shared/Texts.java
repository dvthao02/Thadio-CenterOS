package com.classos.management.shared;

/** Quy ước chuỗi tùy chọn: rỗng hoặc toàn khoảng trắng nghĩa là "không có" (lưu null). */
public final class Texts {

	private Texts() {
	}

	public static String blankToNull(String value) {
		return value == null || value.isBlank() ? null : value.strip();
	}

}
