package com.classos.management.fee;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import com.classos.common.error.ApiException;

class FeeAmountTest {

	@ParameterizedTest
	@ValueSource(strings = { "1", "150000", "150000.0", "150000.00", "1000000000", "000150000" })
	@DisplayName("Chấp nhận số nguyên đồng (kể cả phần lẻ toàn số 0) và chuẩn hóa về scale 0")
	void shouldAcceptWholeDongAmounts(String text) {
		BigDecimal value = FeeAmount.parse(text);
		assertThat(value.scale()).isZero();
		assertThat(value.signum()).isPositive();
	}

	@ParameterizedTest
	@NullAndEmptySource
	@ValueSource(strings = { "0", "0.0", "-1", "-150000", "150000.5", "150000.01", "1.5", "1e5", "1E+5", " 150000", "150000 ", "1,500", "1.500.000",
			"abc", "1000000001", "9999999999999", "+150000", "150000.000" })
	@DisplayName("Từ chối rỗng, 0, âm, có phần lẻ, ký hiệu khoa học, khoảng trắng, dấu phân cách, chữ và số vượt trần")
	void shouldRejectInvalidAmounts(String text) {
		assertThatThrownBy(() -> FeeAmount.parse(text)).isInstanceOf(ApiException.class);
	}

	@Test
	@DisplayName("Định dạng luôn là chuỗi số nguyên thường, không dùng ký hiệu khoa học")
	void shouldFormatAsPlainString() {
		assertThat(FeeAmount.format(new BigDecimal("1500000"))).isEqualTo("1500000");
		assertThat(FeeAmount.format(new BigDecimal("1.5E+6"))).isEqualTo("1500000");
		assertThat(FeeAmount.format(FeeAmount.parse("150000.00"))).isEqualTo("150000");
	}

	@Test
	@DisplayName("Số tiền cộng/nhân bằng BigDecimal không sai số (8 buổi × 150.000 = 1.200.000)")
	void shouldComputeExactly() {
		assertThat(FeeAmount.parse("150000").multiply(BigDecimal.valueOf(8))).isEqualByComparingTo("1200000");
		assertThat(FeeAmount.parse("1200000").subtract(FeeAmount.parse("500000"))).isEqualByComparingTo("700000");
	}

	@Test
	@DisplayName("Số tiền điều chỉnh có dấu: nhận số nguyên đồng khác 0 (âm hoặc dương, có/không dấu +)")
	void shouldParseSignedAdjustments() {
		assertThat(FeeAmount.parseSigned("-50000")).isEqualByComparingTo("-50000");
		assertThat(FeeAmount.parseSigned("+20000")).isEqualByComparingTo("20000");
		assertThat(FeeAmount.parseSigned("20000.00")).isEqualByComparingTo("20000");
		assertThat(FeeAmount.parseSigned("-1000000000")).isEqualByComparingTo("-1000000000");
	}

	@ParameterizedTest
	@NullAndEmptySource
	@ValueSource(strings = { "0", "-0", "+0", "1.5", "-1.5", "1e3", "abc", "1,000", " 5", "1000000001", "-1000000001", "--5" })
	@DisplayName("Số tiền điều chỉnh không hợp lệ bị từ chối")
	void shouldRejectInvalidSignedAdjustments(String text) {
		assertThatThrownBy(() -> FeeAmount.parseSigned(text)).isInstanceOf(ApiException.class);
	}

}
