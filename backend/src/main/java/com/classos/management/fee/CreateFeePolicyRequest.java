package com.classos.management.fee;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * {@code amount} là chuỗi số nguyên đồng VND (ví dụ "150000"); loại, mức giá và số buổi của gói không đổi được sau khi tạo (BR-005).
 * {@code sessionsCount} bắt buộc (1-500) khi {@code type = PACKAGE} và phải để trống với loại khác.
 */
public record CreateFeePolicyRequest(@NotBlank @Size(max = 150) String name, @NotNull FeePolicyType type, @NotBlank String amount,
		@Size(max = 500) String note, Integer sessionsCount) {
}
