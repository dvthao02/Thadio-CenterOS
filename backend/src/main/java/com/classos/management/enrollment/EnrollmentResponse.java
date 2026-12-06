package com.classos.management.enrollment;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

public record EnrollmentResponse(UUID id, UUID studentId, String studentName, UUID classId, LocalDate effectiveFrom,
		LocalDate effectiveTo, EnrollmentStatus status, OffsetDateTime createdAt, long version) {
}
