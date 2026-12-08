package com.classos.platform.subscription;

import java.math.BigDecimal;
import java.time.LocalDate;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public final class SaasPaymentRequests {

	private SaasPaymentRequests() {
	}

	/** {@code amount} là số đồng thực nhận (có thể khác giá niêm yết khi giảm giá). {@code receivedOn} trống = hôm nay. */
	public record Record(@NotBlank @Pattern(regexp = "[A-Z][A-Z_]{1,29}") String planCode, @NotNull @Min(1) @Max(36) Integer months,
			@NotNull @Positive @Digits(integer = 14, fraction = 0) BigDecimal amount, @NotNull @Pattern(regexp = "CASH|BANK_TRANSFER") String method,
			LocalDate receivedOn, @Size(max = 500) String note) {
	}

	public record Void(@NotNull VoidReason reason) {
	}

	public enum VoidReason {
		WRONG_AMOUNT, WRONG_CENTER, DUPLICATE, REFUNDED, OTHER
	}

}
