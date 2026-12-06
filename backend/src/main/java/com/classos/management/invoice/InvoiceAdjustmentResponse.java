package com.classos.management.invoice;

import java.time.OffsetDateTime;
import java.util.UUID;

/** {@code amount} là chuỗi số nguyên đồng CÓ DẤU (âm = giảm số phải thu). */
public record InvoiceAdjustmentResponse(UUID id, String amount, String reason, OffsetDateTime createdAt, UUID createdBy) {
}
