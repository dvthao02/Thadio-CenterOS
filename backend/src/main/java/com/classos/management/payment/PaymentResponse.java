package com.classos.management.payment;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/** {@code amount} là chuỗi số nguyên đồng. Phiếu thu nội bộ, không phải hóa đơn điện tử. */
public record PaymentResponse(UUID id, UUID studentId, String studentName, String amount, String currency, PaymentMethod method, LocalDate receivedOn,
		String note, PaymentStatus status, UUID recordedBy, OffsetDateTime recordedAt, OffsetDateTime voidedAt, String voidReason, long version,
		List<PaymentAllocationResponse> allocations) {
}
