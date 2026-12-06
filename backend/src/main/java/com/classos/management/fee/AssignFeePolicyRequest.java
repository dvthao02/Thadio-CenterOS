package com.classos.management.fee;

import java.time.LocalDate;
import java.util.UUID;

import jakarta.validation.constraints.NotNull;

/** {@code effectiveFrom} vắng thì là hôm nay (theo ngày nghiệp vụ của tổ chức). Phải sau ngày bắt đầu của chính sách đang áp dụng. */
public record AssignFeePolicyRequest(@NotNull UUID feePolicyId, LocalDate effectiveFrom) {
}
