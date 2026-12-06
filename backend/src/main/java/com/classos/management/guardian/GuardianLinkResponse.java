package com.classos.management.guardian;

import java.time.OffsetDateTime;
import java.util.UUID;

public record GuardianLinkResponse(UUID guardianId, String fullName, String phone, String email, GuardianRelationship relationship,
		boolean isPrimary, GuardianLinkStatus status, OffsetDateTime createdAt, OffsetDateTime revokedAt) {
}
