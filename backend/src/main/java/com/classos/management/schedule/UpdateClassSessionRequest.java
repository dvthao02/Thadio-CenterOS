package com.classos.management.schedule;

import java.time.LocalDate;
import java.time.LocalTime;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Đổi lịch một buổi còn SCHEDULED; thay toàn bộ (ngày, giờ, ghi chú). */
public record UpdateClassSessionRequest(@NotNull LocalDate date, @NotNull LocalTime startTime, @NotNull LocalTime endTime,
		@Size(max = 500) String note, long version) {
}
