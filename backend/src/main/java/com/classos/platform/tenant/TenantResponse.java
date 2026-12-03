package com.classos.platform.tenant;

import java.time.OffsetDateTime;
import java.util.UUID;
import com.classos.tenancy.registry.TenantStatus;

/** DTO trả về client. Cố ý không có {@code schemaName} và {@code version}. */
public record TenantResponse(
		UUID id,
		String slug,
		String name,
		TenantStatus status,
		OffsetDateTime createdAt,
		OffsetDateTime updatedAt) {
}
