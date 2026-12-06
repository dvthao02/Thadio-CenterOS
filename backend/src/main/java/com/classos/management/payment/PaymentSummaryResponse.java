package com.classos.management.payment;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

public record PaymentSummaryResponse(UUID id, UUID studentId, String studentName, String amount, String currency, PaymentMethod method, LocalDate receivedOn,
		PaymentStatus status, OffsetDateTime recordedAt, long version) {
}
