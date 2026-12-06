package com.classos.management.schedule;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Set;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

/** Sinh buổi học lặp hàng tuần trong [fromDate, toDate] (tối đa 366 ngày, tối đa 200 buổi); buổi trùng/chồng giờ buổi đã có thì bỏ qua. */
public record GenerateClassSessionsRequest(@NotNull LocalDate fromDate, @NotNull LocalDate toDate, @NotEmpty Set<DayOfWeek> weekdays,
		@NotNull LocalTime startTime, @NotNull LocalTime endTime) {
}
