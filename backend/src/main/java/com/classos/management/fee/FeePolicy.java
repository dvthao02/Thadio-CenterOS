package com.classos.management.fee;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

import com.classos.management.shared.RecordStatus;

/** Bản ghi {@code fee_policies}. Lớp có setter vì MyBatis nạp qua setter. */
public class FeePolicy {

	private UUID id;
	private String name;
	private FeePolicyType type;
	private BigDecimal amount;
	private String currency;
	private String note;
	private Integer sessionsCount;
	private RecordStatus status;
	private OffsetDateTime createdAt;
	private OffsetDateTime updatedAt;
	private long version;

	public UUID getId() { return id; }
	public void setId(UUID id) { this.id = id; }
	public String getName() { return name; }
	public void setName(String name) { this.name = name; }
	public FeePolicyType getType() { return type; }
	public void setType(FeePolicyType type) { this.type = type; }
	public BigDecimal getAmount() { return amount; }
	public void setAmount(BigDecimal amount) { this.amount = amount; }
	public String getCurrency() { return currency; }
	public void setCurrency(String currency) { this.currency = currency; }
	public String getNote() { return note; }
	public void setNote(String note) { this.note = note; }
	public Integer getSessionsCount() { return sessionsCount; }
	public void setSessionsCount(Integer sessionsCount) { this.sessionsCount = sessionsCount; }
	public RecordStatus getStatus() { return status; }
	public void setStatus(RecordStatus status) { this.status = status; }
	public OffsetDateTime getCreatedAt() { return createdAt; }
	public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }
	public OffsetDateTime getUpdatedAt() { return updatedAt; }
	public void setUpdatedAt(OffsetDateTime updatedAt) { this.updatedAt = updatedAt; }
	public long getVersion() { return version; }
	public void setVersion(long version) { this.version = version; }

}
