package com.classos.management.report;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Tiền đã thu trong một tháng (theo ngày thu, phiếu chưa hủy). Lớp có setter vì MyBatis nạp qua setter. */
public class CollectionRow {

	private LocalDate month;
	private int paymentCount;
	private BigDecimal cashAmount;
	private BigDecimal bankTransferAmount;
	private BigDecimal totalAmount;

	public LocalDate getMonth() { return month; }
	public void setMonth(LocalDate month) { this.month = month; }
	public int getPaymentCount() { return paymentCount; }
	public void setPaymentCount(int paymentCount) { this.paymentCount = paymentCount; }
	public BigDecimal getCashAmount() { return cashAmount; }
	public void setCashAmount(BigDecimal cashAmount) { this.cashAmount = cashAmount; }
	public BigDecimal getBankTransferAmount() { return bankTransferAmount; }
	public void setBankTransferAmount(BigDecimal bankTransferAmount) { this.bankTransferAmount = bankTransferAmount; }
	public BigDecimal getTotalAmount() { return totalAmount; }
	public void setTotalAmount(BigDecimal totalAmount) { this.totalAmount = totalAmount; }

}
