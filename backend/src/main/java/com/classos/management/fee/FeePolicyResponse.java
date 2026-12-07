package com.classos.management.fee;

import java.time.OffsetDateTime;
import java.util.UUID;

import com.classos.management.shared.RecordStatus;

/** {@code amount} là chuỗi số nguyên đồng (ví dụ "150000"), kèm {@code currency}. */
public record FeePolicyResponse(UUID id, String name, FeePolicyType type, String amount, String currency, String note, Integer sessionsCount, RecordStatus status,
		OffsetDateTime createdAt, OffsetDateTime updatedAt, long version) {
}
