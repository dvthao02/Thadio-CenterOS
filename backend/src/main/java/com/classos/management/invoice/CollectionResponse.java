package com.classos.management.invoice;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/** Mọi hóa đơn chưa hủy của một kỳ (có thể lọc theo lớp) cho màn thu học phí theo đợt. */
public record CollectionResponse(String period, boolean periodEnded, List<Item> items) {

	public record Item(UUID id, UUID studentId, String studentName, InvoiceStatus status, long version, String invoiceNumber, String payableTotal,
			String outstandingTotal, PaymentStatus paymentStatus, OffsetDateTime lastNotifiedAt) {
	}

}
