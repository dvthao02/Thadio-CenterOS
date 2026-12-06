package com.classos.management.schedule;

import java.time.LocalDate;
import java.time.LocalTime;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Ngày và giờ theo múi giờ của tổ chức (Asia/Ho_Chi_Minh), định dạng {@code YYYY-MM-DD} và {@code HH:mm}. */
public record CreateClassSessionRequest(@NotNull LocalDate date, @NotNull LocalTime startTime, @NotNull LocalTime endTime,
		@Size(max = 500) String note) {
}
