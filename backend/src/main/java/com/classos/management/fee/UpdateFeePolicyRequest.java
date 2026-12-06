package com.classos.management.fee;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/** Chỉ đổi tên và ghi chú (loại và mức giá bất biến). {@code version} là khóa lạc quan. */
public record UpdateFeePolicyRequest(@NotBlank @Size(max = 150) String name, @Size(max = 500) String note, @PositiveOrZero long version) {
}
