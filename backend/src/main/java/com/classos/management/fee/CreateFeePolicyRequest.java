package com.classos.management.fee;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** {@code amount} là chuỗi số nguyên đồng VND (ví dụ "150000"); loại và mức giá không đổi được sau khi tạo (BR-005). */
public record CreateFeePolicyRequest(@NotBlank @Size(max = 150) String name, @NotNull FeePolicyType type, @NotBlank String amount,
		@Size(max = 500) String note) {
}
