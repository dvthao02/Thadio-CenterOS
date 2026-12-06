package com.classos.management.attendance;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

import com.classos.management.schedule.ClassSessionStatus;

/** Danh sách điểm danh của một buổi: học viên có ghi danh còn hiệu lực trong ngày học. */
public record AttendanceSheetResponse(UUID classId, UUID sessionId, ClassSessionStatus sessionStatus, LocalDate date,
		LocalTime startTime, LocalTime endTime, int totalStudents, int markedCount, List<AttendanceItemResponse> items) {
}
