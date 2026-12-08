package com.classos.platform.audit;

import java.time.OffsetDateTime;
import java.util.UUID;

/** Bộ lọc đã kiểm tra; {@code until} là mốc loại trừ. */
record AuditLogFilter(String category, String action, UUID userId, UUID tenantId, OffsetDateTime since, OffsetDateTime until) {
}
