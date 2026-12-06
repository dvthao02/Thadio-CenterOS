package com.classos.management.invoice;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;

import com.classos.common.error.ApiException;
import com.classos.common.error.ErrorCode;

/** Kỳ tính phí = một tháng dương lịch, viết {@code YYYY-MM}. Ngày bắt đầu/kết thúc tính theo ngày nghiệp vụ của tổ chức. */
public record BillingPeriod(YearMonth month) {

	public static BillingPeriod parse(String text) {
		if (text == null || !text.matches("^[0-9]{4}-(0[1-9]|1[0-2])$")) {
			throw invalid();
		}
		try {
			return new BillingPeriod(YearMonth.parse(text));
		}
		catch (DateTimeParseException e) {
			throw invalid();
		}
	}

	public static BillingPeriod of(LocalDate startDate) {
		return new BillingPeriod(YearMonth.from(startDate));
	}

	public LocalDate start() {
		return month.atDay(1);
	}

	public LocalDate end() {
		return month.atEndOfMonth();
	}

	@Override
	public String toString() {
		return month.toString();
	}

	private static ApiException invalid() {
		return new ApiException(ErrorCode.VALIDATION_FAILED, "Kỳ tính phí phải có dạng YYYY-MM (ví dụ \"2026-11\").");
	}

}
