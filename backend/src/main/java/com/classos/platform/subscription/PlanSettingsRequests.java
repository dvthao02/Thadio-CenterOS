package com.classos.platform.subscription;

import java.math.BigDecimal;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;

public final class PlanSettingsRequests {

	private PlanSettingsRequests() {
	}

	/** {@code studentLimit} null = không giới hạn. {@code version} lấy từ lần đọc trước. */
	public record UpdatePlan(@Min(1) @Max(1_000_000) Integer studentLimit, @NotNull @PositiveOrZero @Digits(integer = 14, fraction = 0) BigDecimal monthlyPrice,
			@NotNull Integer version) {
	}

	public record UpdateSettings(@NotNull @Min(1) @Max(90) Integer trialDays, @NotBlank @Pattern(regexp = "[A-Z][A-Z_]{1,29}") String trialPlanCode,
			@NotNull @Min(1) @Max(60) Integer expiringDays, @NotNull Integer version) {
	}

}
