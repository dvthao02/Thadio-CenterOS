package com.classos.management.enrollment;

import java.time.LocalDate;
import java.util.UUID;

import jakarta.validation.constraints.NotNull;

/** {@code effectiveFrom} vắng thì là hôm nay (theo ngày nghiệp vụ của tổ chức). */
public record CreateEnrollmentRequest(@NotNull UUID studentId, LocalDate effectiveFrom) {
}
