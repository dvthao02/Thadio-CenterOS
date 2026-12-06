package com.classos.management.payment;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

/** Bản ghi {@code payments} kèm tên học viên. Lớp có setter vì MyBatis nạp qua setter. */
public class Payment {

	private UUID id;
	private UUID studentId;
	private String studentName;
	private BigDecimal amount;
	private String currency;
	private PaymentMethod method;
	private LocalDate receivedOn;
	private String note;
	private PaymentStatus status;
	private UUID recordedBy;
	private OffsetDateTime recordedAt;
	private OffsetDateTime voidedAt;
	private String voidReason;
	private long version;

	public UUID getId() { return id; }
	public void setId(UUID id) { this.id = id; }
	public UUID getStudentId() { return studentId; }
	public void setStudentId(UUID studentId) { this.studentId = studentId; }
	public String getStudentName() { return studentName; }
	public void setStudentName(String studentName) { this.studentName = studentName; }
	public BigDecimal getAmount() { return amount; }
	public void setAmount(BigDecimal amount) { this.amount = amount; }
	public String getCurrency() { return currency; }
	public void setCurrency(String currency) { this.currency = currency; }
	public PaymentMethod getMethod() { return method; }
	public void setMethod(PaymentMethod method) { this.method = method; }
	public LocalDate getReceivedOn() { return receivedOn; }
	public void setReceivedOn(LocalDate receivedOn) { this.receivedOn = receivedOn; }
	public String getNote() { return note; }
	public void setNote(String note) { this.note = note; }
	public PaymentStatus getStatus() { return status; }
	public void setStatus(PaymentStatus status) { this.status = status; }
	public UUID getRecordedBy() { return recordedBy; }
	public void setRecordedBy(UUID recordedBy) { this.recordedBy = recordedBy; }
	public OffsetDateTime getRecordedAt() { return recordedAt; }
	public void setRecordedAt(OffsetDateTime recordedAt) { this.recordedAt = recordedAt; }
	public OffsetDateTime getVoidedAt() { return voidedAt; }
	public void setVoidedAt(OffsetDateTime voidedAt) { this.voidedAt = voidedAt; }
	public String getVoidReason() { return voidReason; }
	public void setVoidReason(String voidReason) { this.voidReason = voidReason; }
	public long getVersion() { return version; }
	public void setVersion(long version) { this.version = version; }

}
