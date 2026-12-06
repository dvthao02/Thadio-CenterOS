package com.classos.management.report;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/** Công nợ của một học viên (hóa đơn đã phát hành còn phải thu). Lớp có setter vì MyBatis nạp qua setter. */
public class ReceivableRow {

	private UUID studentId;
	private String studentName;
	private int invoiceCount;
	private BigDecimal payableTotal;
	private BigDecimal paidTotal;
	private BigDecimal outstandingTotal;
	private LocalDate oldestPeriod;

	public UUID getStudentId() { return studentId; }
	public void setStudentId(UUID studentId) { this.studentId = studentId; }
	public String getStudentName() { return studentName; }
	public void setStudentName(String studentName) { this.studentName = studentName; }
	public int getInvoiceCount() { return invoiceCount; }
	public void setInvoiceCount(int invoiceCount) { this.invoiceCount = invoiceCount; }
	public BigDecimal getPayableTotal() { return payableTotal; }
	public void setPayableTotal(BigDecimal payableTotal) { this.payableTotal = payableTotal; }
	public BigDecimal getPaidTotal() { return paidTotal; }
	public void setPaidTotal(BigDecimal paidTotal) { this.paidTotal = paidTotal; }
	public BigDecimal getOutstandingTotal() { return outstandingTotal; }
	public void setOutstandingTotal(BigDecimal outstandingTotal) { this.outstandingTotal = outstandingTotal; }
	public LocalDate getOldestPeriod() { return oldestPeriod; }
	public void setOldestPeriod(LocalDate oldestPeriod) { this.oldestPeriod = oldestPeriod; }

}
