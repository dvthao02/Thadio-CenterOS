package com.classos.management.invoice;

import java.time.OffsetDateTime;
import java.util.UUID;

public record InvoiceSummaryResponse(UUID id, UUID studentId, String studentName, String period, InvoiceStatus status, String currency, String total,
		String payableTotal, String paidTotal, String outstandingTotal, PaymentStatus paymentStatus, String invoiceNumber, OffsetDateTime createdAt, long version) {
}
