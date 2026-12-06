package com.classos.management.classroom;

import java.time.OffsetDateTime;
import java.util.UUID;

public record ClassTeacherResponse(UUID teacherId, String fullName, ClassTeacherStatus status, OffsetDateTime assignedAt,
		OffsetDateTime removedAt) {
}
