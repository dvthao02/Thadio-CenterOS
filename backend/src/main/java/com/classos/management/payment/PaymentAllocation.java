package com.classos.management.payment;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/** Phân bổ một phiếu thu vào một hóa đơn. Lớp có setter vì MyBatis nạp qua setter. */
public class PaymentAllocation {

	private UUID invoiceId;
	private String invoiceNumber;
	private LocalDate periodStart;
	private BigDecimal amount;

	public UUID getInvoiceId() { return invoiceId; }
	public void setInvoiceId(UUID invoiceId) { this.invoiceId = invoiceId; }
	public String getInvoiceNumber() { return invoiceNumber; }
	public void setInvoiceNumber(String invoiceNumber) { this.invoiceNumber = invoiceNumber; }
	public LocalDate getPeriodStart() { return periodStart; }
	public void setPeriodStart(LocalDate periodStart) { this.periodStart = periodStart; }
	public BigDecimal getAmount() { return amount; }
	public void setAmount(BigDecimal amount) { this.amount = amount; }

}
