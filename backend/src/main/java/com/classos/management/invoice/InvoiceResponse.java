package com.classos.management.invoice;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/** {@code period} dạng YYYY-MM; {@code total} là chuỗi số nguyên đồng; {@code warnings} chỉ có khi vừa tính/tính lại (GET trả rỗng). */
public record InvoiceResponse(UUID id, UUID studentId, String studentName, String period, InvoiceStatus status, String currency, String total,
		String invoiceNumber, OffsetDateTime issuedAt, OffsetDateTime createdAt, OffsetDateTime updatedAt, long version,
		List<InvoiceItemResponse> items, List<InvoiceWarningResponse> warnings) {
}
