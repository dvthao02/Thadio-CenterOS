package com.classos.management.student;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

import com.classos.management.shared.RecordStatus;

public record StudentResponse(UUID id, String fullName, LocalDate birthDate, String phone, String email, String note,
		RecordStatus status, OffsetDateTime createdAt, OffsetDateTime updatedAt, long version) {
}
