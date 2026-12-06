package com.classos.management.attendance;

import java.time.OffsetDateTime;
import java.util.UUID;

/** {@code status} null nghĩa là chưa điểm danh. */
public record AttendanceItemResponse(UUID enrollmentId, UUID studentId, String studentName, AttendanceStatus status, String note,
		OffsetDateTime markedAt, UUID markedBy) {
}
