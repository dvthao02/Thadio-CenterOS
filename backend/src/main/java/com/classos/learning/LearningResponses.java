package com.classos.learning;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/** Dữ liệu trả cho Learning Portal. Tiền là chuỗi thập phân (VND nguyên đồng), thời điểm là ISO-8601 có offset. */
public final class LearningResponses {

	private LearningResponses() {
	}

	public record EnrolledClass(UUID classId, String className, String subject, LocalDate effectiveFrom, LocalDate effectiveTo, String status) {
	}

	public record ChildSummary(UUID studentId, String fullName, LocalDate birthDate, String relationship, boolean isPrimary, List<EnrolledClass> classes) {
	}

	public record ChildrenResponse(List<ChildSummary> items) {
	}

	public record ScheduleSession(UUID sessionId, UUID classId, String className, OffsetDateTime startsAt, OffsetDateTime endsAt, String status, String note,
			String cancelReason) {
	}

	public record ScheduleResponse(LocalDate from, LocalDate to, List<ScheduleSession> items) {
	}

	public record AttendanceEntry(UUID sessionId, UUID classId, String className, OffsetDateTime startsAt, String status) {
	}

	public record AttendanceCounts(int present, int late, int absentExcused, int absentUnexcused) {
	}

	public record AttendanceResponse(LocalDate from, LocalDate to, AttendanceCounts totals, List<AttendanceEntry> items) {
	}

	public record InvoiceSummary(UUID id, String invoiceNumber, LocalDate periodStart, OffsetDateTime issuedAt, String total, String adjustmentsTotal,
			String payableTotal, String paidTotal, String outstandingTotal, String paymentStatus) {
	}

	public record InvoiceList(List<InvoiceSummary> items) {
	}

	public record InvoiceItem(String className, String description, int quantity, String unitAmount, String amount) {
	}

	public record InvoiceAdjustment(String amount, String reason, OffsetDateTime createdAt) {
	}

	/** Mã VietQR thu đúng số còn phải thu; {@code payload} đưa vào mã QR (hoặc dùng {@code payment-qr.svg}). */
	public record PaymentQr(UUID invoiceId, String invoiceNumber, String amount, String bankName, String accountNumber, String accountName,
			String transferNote, String payload) {
	}

	public record InvoiceDetail(InvoiceSummary invoice, List<InvoiceItem> items, List<InvoiceAdjustment> adjustments) {
	}

	public record PaymentAllocation(UUID invoiceId, String invoiceNumber, String amount) {
	}

	public record PaymentEntry(UUID id, String amount, String method, LocalDate receivedOn, OffsetDateTime recordedAt, List<PaymentAllocation> allocations) {
	}

	public record PaymentList(List<PaymentEntry> items) {
	}

}
