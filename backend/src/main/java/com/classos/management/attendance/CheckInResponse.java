package com.classos.management.attendance;

import java.util.UUID;

/** {@code alreadyMarked=true}: học viên đã có điểm danh trước đó nên KHÔNG bị ghi đè; {@code status} là trạng thái hiện có. {@code markedCount}/{@code totalStudents} để màn quét hiện tiến độ. */
public record CheckInResponse(UUID studentId, String studentName, UUID enrollmentId, AttendanceStatus status, boolean alreadyMarked, int markedCount,
		int totalStudents) {
}
