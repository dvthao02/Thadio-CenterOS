package com.classos.management.report;

import java.math.BigDecimal;

/** Tổng toàn bộ kết quả lọc (không chỉ trang hiện tại). Lớp có setter vì MyBatis nạp qua setter. */
public class ReceivableTotals {

	private int studentCount;
	private BigDecimal payableTotal = BigDecimal.ZERO;
	private BigDecimal paidTotal = BigDecimal.ZERO;
	private BigDecimal outstandingTotal = BigDecimal.ZERO;

	public int getStudentCount() { return studentCount; }
	public void setStudentCount(int studentCount) { this.studentCount = studentCount; }
	public BigDecimal getPayableTotal() { return payableTotal; }
	public void setPayableTotal(BigDecimal payableTotal) { this.payableTotal = payableTotal; }
	public BigDecimal getPaidTotal() { return paidTotal; }
	public void setPaidTotal(BigDecimal paidTotal) { this.paidTotal = paidTotal; }
	public BigDecimal getOutstandingTotal() { return outstandingTotal; }
	public void setOutstandingTotal(BigDecimal outstandingTotal) { this.outstandingTotal = outstandingTotal; }

}
