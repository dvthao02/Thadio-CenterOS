package com.classos.management.invoice;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

/** Bản ghi {@code invoices} kèm tên học viên. Lớp có setter vì MyBatis nạp qua setter. */
public class Invoice {

	private UUID id;
	private UUID studentId;
	private String studentName;
	private LocalDate periodStart;
	private InvoiceStatus status;
	private String currency;
	private BigDecimal total;
	private String invoiceNumber;
	private OffsetDateTime issuedAt;
	private BigDecimal adjustmentsTotal = BigDecimal.ZERO;
	private BigDecimal paidTotal = BigDecimal.ZERO;
	private OffsetDateTime voidedAt;
	private String voidReason;
	private OffsetDateTime createdAt;
	private OffsetDateTime updatedAt;
	private long version;
	private OffsetDateTime lastNotifiedAt;

	public UUID getId() { return id; }
	public void setId(UUID id) { this.id = id; }
	public UUID getStudentId() { return studentId; }
	public void setStudentId(UUID studentId) { this.studentId = studentId; }
	public String getStudentName() { return studentName; }
	public void setStudentName(String studentName) { this.studentName = studentName; }
	public LocalDate getPeriodStart() { return periodStart; }
	public void setPeriodStart(LocalDate periodStart) { this.periodStart = periodStart; }
	public InvoiceStatus getStatus() { return status; }
	public void setStatus(InvoiceStatus status) { this.status = status; }
	public String getCurrency() { return currency; }
	public void setCurrency(String currency) { this.currency = currency; }
	public BigDecimal getTotal() { return total; }
	public void setTotal(BigDecimal total) { this.total = total; }
	public String getInvoiceNumber() { return invoiceNumber; }
	public void setInvoiceNumber(String invoiceNumber) { this.invoiceNumber = invoiceNumber; }
	public OffsetDateTime getIssuedAt() { return issuedAt; }
	public void setIssuedAt(OffsetDateTime issuedAt) { this.issuedAt = issuedAt; }
	public BigDecimal getAdjustmentsTotal() { return adjustmentsTotal; }
	public void setAdjustmentsTotal(BigDecimal adjustmentsTotal) { this.adjustmentsTotal = adjustmentsTotal; }
	public BigDecimal getPaidTotal() { return paidTotal; }
	public void setPaidTotal(BigDecimal paidTotal) { this.paidTotal = paidTotal; }
	public BigDecimal getOutstandingTotal() { return status == InvoiceStatus.ISSUED ? getPayableTotal().subtract(paidTotal) : BigDecimal.ZERO; }
	/** Suy ra từ số đã thu và số phải thu; chỉ có nghĩa với hóa đơn đã phát hành. */
	public PaymentStatus getPaymentStatus() {
		if (status != InvoiceStatus.ISSUED) {
			return null;
		}
		if (paidTotal.signum() == 0 && getPayableTotal().signum() > 0) {
			return PaymentStatus.UNPAID;
		}
		return paidTotal.compareTo(getPayableTotal()) >= 0 ? PaymentStatus.PAID : PaymentStatus.PARTIAL;
	}
	public OffsetDateTime getVoidedAt() { return voidedAt; }
	public void setVoidedAt(OffsetDateTime voidedAt) { this.voidedAt = voidedAt; }
	public String getVoidReason() { return voidReason; }
	public void setVoidReason(String voidReason) { this.voidReason = voidReason; }
	public BigDecimal getPayableTotal() { return total.add(adjustmentsTotal); }
	public OffsetDateTime getCreatedAt() { return createdAt; }
	public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }
	public OffsetDateTime getUpdatedAt() { return updatedAt; }
	public void setUpdatedAt(OffsetDateTime updatedAt) { this.updatedAt = updatedAt; }
	public long getVersion() { return version; }
	public void setVersion(long version) { this.version = version; }
	/** Chỉ được nạp ở truy vấn đợt thu. */
	public OffsetDateTime getLastNotifiedAt() { return lastNotifiedAt; }
	public void setLastNotifiedAt(OffsetDateTime lastNotifiedAt) { this.lastNotifiedAt = lastNotifiedAt; }

}
