package com.classos.learning;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

/** Dòng kết quả truy vấn của Learning Portal. MyBatis nạp thẳng vào trường công khai nên không cần getter/setter. */
final class LearningRows {

	private LearningRows() {
	}

	public static class Child {
		public UUID studentId;
		public String fullName;
		public LocalDate birthDate;
		public String relationship;
		public boolean isPrimary;
	}

	public static class ClassRow {
		public UUID classId;
		public String className;
		public String subject;
		public LocalDate effectiveFrom;
		public LocalDate effectiveTo;
		public String status;
	}

	public static class SessionRow {
		public UUID sessionId;
		public UUID classId;
		public String className;
		public OffsetDateTime startsAt;
		public OffsetDateTime endsAt;
		public String status;
		public String note;
		public String cancelReason;
	}

	public static class AttendanceRow {
		public UUID sessionId;
		public UUID classId;
		public String className;
		public OffsetDateTime startsAt;
		public String status;
	}

	public static class InvoiceRow {
		public UUID id;
		public String invoiceNumber;
		public LocalDate periodStart;
		public OffsetDateTime issuedAt;
		public BigDecimal total;
		public BigDecimal adjustmentsTotal;
		public BigDecimal paidTotal;
	}

	public static class BankAccountRow {
		public String bankBin;
		public String bankName;
		public String accountNumber;
		public String accountName;
	}

	public static class ItemRow {
		public String className;
		public String description;
		public int quantity;
		public BigDecimal unitAmount;
		public BigDecimal amount;
	}

	public static class AdjustmentRow {
		public BigDecimal amount;
		public String reason;
		public OffsetDateTime createdAt;
	}

	public static class PaymentRow {
		public UUID id;
		public BigDecimal amount;
		public String method;
		public LocalDate receivedOn;
		public OffsetDateTime recordedAt;
	}

	public static class AllocationRow {
		public UUID paymentId;
		public UUID invoiceId;
		public String invoiceNumber;
		public BigDecimal amount;
	}

}
