package com.classos.management.payment;

import java.math.BigDecimal;
import java.util.UUID;

/** Hóa đơn đã phát hành còn phải thu (đã khóa dòng khi đọc). Lớp có setter vì MyBatis nạp qua setter. */
public class OutstandingInvoice {

	private UUID id;
	private String invoiceNumber;
	private BigDecimal outstanding;

	public UUID getId() { return id; }
	public void setId(UUID id) { this.id = id; }
	public String getInvoiceNumber() { return invoiceNumber; }
	public void setInvoiceNumber(String invoiceNumber) { this.invoiceNumber = invoiceNumber; }
	public BigDecimal getOutstanding() { return outstanding; }
	public void setOutstanding(BigDecimal outstanding) { this.outstanding = outstanding; }

}
