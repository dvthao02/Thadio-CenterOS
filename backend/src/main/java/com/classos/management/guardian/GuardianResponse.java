package com.classos.management.guardian;

import java.time.OffsetDateTime;
import java.util.UUID;

import com.classos.management.shared.RecordStatus;

public record GuardianResponse(UUID id, String fullName, String phone, String email, RecordStatus status,
		OffsetDateTime createdAt, OffsetDateTime updatedAt, long version) {
}
