package com.classos.management.branch;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/** Đổi tên chi nhánh. {@code version} là phiên bản client đang xem (khóa lạc quan): lệch thì 409. */
public record UpdateBranchRequest(@NotBlank @Size(max = 100) String name, @PositiveOrZero long version) {
}
