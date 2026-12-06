package com.classos.management.invoice;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/**
 * {@code period} dạng YYYY-MM; tiền là chuỗi số nguyên đồng. {@code total} là tổng các dòng (bất biến sau phát hành), {@code adjustmentsTotal} là tổng
 * điều chỉnh có dấu, {@code payableTotal = total + adjustmentsTotal} là số phải thu, {@code paidTotal} là tổng phân bổ của các phiếu thu chưa hủy, {@code outstandingTotal = payableTotal - paidTotal} (0 nếu chưa phát hành), {@code paymentStatus} suy ra (null nếu chưa phát hành). {@code warnings} chỉ có khi vừa tính/tính lại (GET trả rỗng).
 */
public record InvoiceResponse(UUID id, UUID studentId, String studentName, String period, InvoiceStatus status, String currency, String total,
		String adjustmentsTotal, String payableTotal, String paidTotal, String outstandingTotal, PaymentStatus paymentStatus, String invoiceNumber, OffsetDateTime issuedAt, OffsetDateTime voidedAt, String voidReason,
		OffsetDateTime createdAt, OffsetDateTime updatedAt, long version, List<InvoiceItemResponse> items, List<InvoiceAdjustmentResponse> adjustments,
		List<InvoiceWarningResponse> warnings) {
}
