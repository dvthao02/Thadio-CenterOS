package com.classos.platform.subscription;

import java.time.LocalDate;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** {@code status} chỉ nhận TRIAL (bắt buộc {@code endsOn}) hoặc ACTIVE ({@code endsOn} trống = không hết hạn). */
public record SubscriptionRequest(@NotBlank @Pattern(regexp = "[A-Z][A-Z_]{1,29}") String planCode, @NotNull SubscriptionStatus status, LocalDate endsOn,
		@Size(max = 500) String note) {
}
