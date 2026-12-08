package com.classos.management.classroom;

import java.time.LocalDate;

import jakarta.validation.constraints.NotNull;

/** {@code effectiveTo}: ngày học cuối khi chuyển sang COMPLETED hoặc ARCHIVED; bỏ trống là hôm nay. */
public record ChangeClassStatusRequest(@NotNull ClassStatus target, LocalDate effectiveTo) {
}
