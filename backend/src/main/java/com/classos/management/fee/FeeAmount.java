package com.classos.management.fee;

import java.math.BigDecimal;

import com.classos.common.error.ApiException;
import com.classos.common.error.ErrorCode;

/**
 * Số tiền VND dạng chuỗi thập phân không có phần lẻ (BR-007: không float/double; JSON truyền chuỗi để JavaScript không làm tròn).
 * Chấp nhận "150000" (và "150000.00" khi phần lẻ bằng 0), từ chối "150000.5", số âm, số 0, ký hiệu khoa học, khoảng trắng và quá lớn.
 */
public final class FeeAmount {

	public static final BigDecimal MAX = new BigDecimal("1000000000");

	private FeeAmount() {
	}

	public static BigDecimal parse(String text) {
		if (text == null || !text.matches("^[0-9]{1,12}(\\.0{1,2})?$")) {
			throw invalid();
		}
		BigDecimal value = new BigDecimal(text).setScale(0, java.math.RoundingMode.UNNECESSARY);
		if (value.signum() <= 0 || value.compareTo(MAX) > 0) {
			throw invalid();
		}
		return value;
	}

	/** Số tiền điều chỉnh có dấu: số nguyên đồng khác 0, tối đa 1.000.000.000 theo giá trị tuyệt đối (ví dụ "-50000" hoặc "+50000"). */
	public static BigDecimal parseSigned(String text) {
		if (text == null || !text.matches("^[+-]?[0-9]{1,12}(\\.0{1,2})?$")) {
			throw invalidSigned();
		}
		BigDecimal value = new BigDecimal(text.startsWith("+") ? text.substring(1) : text).setScale(0, java.math.RoundingMode.UNNECESSARY);
		if (value.signum() == 0 || value.abs().compareTo(MAX) > 0) {
			throw invalidSigned();
		}
		return value;
	}

	public static String format(BigDecimal amount) {
		return amount.toPlainString();
	}

	private static ApiException invalidSigned() {
		return new ApiException(ErrorCode.VALIDATION_FAILED, "Số tiền điều chỉnh phải là số nguyên đồng khác 0, tối đa 1.000.000.000 theo giá trị tuyệt đối (ví dụ \"-50000\").");
	}

	private static ApiException invalid() {
		return new ApiException(ErrorCode.VALIDATION_FAILED, "Số tiền phải là số nguyên đồng VND lớn hơn 0 và không quá 1.000.000.000 (ví dụ \"150000\").");
	}

}
