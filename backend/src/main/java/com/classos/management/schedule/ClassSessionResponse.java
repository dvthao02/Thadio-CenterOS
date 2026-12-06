package com.classos.management.schedule;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.UUID;

/** {@code date/startTime/endTime} là giờ địa phương của tổ chức (Asia/Ho_Chi_Minh); {@code startsAt/endsAt} là thời điểm tuyệt đối. */
public record ClassSessionResponse(UUID id, UUID classId, String className, LocalDate date, LocalTime startTime, LocalTime endTime,
		OffsetDateTime startsAt, OffsetDateTime endsAt, ClassSessionStatus status, String note, String cancelReason,
		OffsetDateTime createdAt, long version) {
}
