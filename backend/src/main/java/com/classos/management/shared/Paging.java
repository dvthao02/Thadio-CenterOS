package com.classos.management.shared;

import com.classos.common.error.ApiException;
import com.classos.common.error.ErrorCode;

/** Kiểm tra tham số phân trang một chỗ duy nhất cho mọi danh sách tenant. */
public final class Paging {

	public static final int MAX_PAGE_SIZE = 100;

	private Paging() {
	}

	public static void validate(int page, int size) {
		if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED,
					"Tham số phân trang không hợp lệ: page >= 0 và 1 <= size <= " + MAX_PAGE_SIZE + ".");
		}
	}

	public static long offset(int page, int size) {
		return (long) page * size;
	}

}
