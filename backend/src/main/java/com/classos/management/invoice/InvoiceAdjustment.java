package com.classos.management.invoice;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

/** Điều chỉnh sau phát hành (chỉ thêm). Lớp có setter vì MyBatis nạp qua setter. */
public class InvoiceAdjustment {

	private UUID id;
	private BigDecimal amount;
	private String reason;
	private OffsetDateTime createdAt;
	private UUID createdBy;

	public UUID getId() { return id; }
	public void setId(UUID id) { this.id = id; }
	public BigDecimal getAmount() { return amount; }
	public void setAmount(BigDecimal amount) { this.amount = amount; }
	public String getReason() { return reason; }
	public void setReason(String reason) { this.reason = reason; }
	public OffsetDateTime getCreatedAt() { return createdAt; }
	public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }
	public UUID getCreatedBy() { return createdBy; }
	public void setCreatedBy(UUID createdBy) { this.createdBy = createdBy; }

}
