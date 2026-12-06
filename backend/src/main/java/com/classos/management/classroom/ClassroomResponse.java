package com.classos.management.classroom;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

public record ClassroomResponse(UUID id, UUID branchId, String name, String subject, ClassStatus status, LocalDate startsOn,
		LocalDate endsOn, OffsetDateTime createdAt, OffsetDateTime updatedAt, long version) {
}
