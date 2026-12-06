package com.classos.management.fee;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/** Chính sách đang/đã áp dụng cho một ghi danh, kèm mức giá hiện hành của chính sách (bất biến nên chính là mức giá lúc áp dụng). Lớp có setter vì MyBatis nạp qua setter. */
public class FeeAssignment {

	private UUID id;
	private UUID feePolicyId;
	private String policyName;
	private FeePolicyType policyType;
	private BigDecimal amount;
	private String currency;
	private LocalDate effectiveFrom;
	private LocalDate effectiveTo;

	public UUID getId() { return id; }
	public void setId(UUID id) { this.id = id; }
	public UUID getFeePolicyId() { return feePolicyId; }
	public void setFeePolicyId(UUID feePolicyId) { this.feePolicyId = feePolicyId; }
	public String getPolicyName() { return policyName; }
	public void setPolicyName(String policyName) { this.policyName = policyName; }
	public FeePolicyType getPolicyType() { return policyType; }
	public void setPolicyType(FeePolicyType policyType) { this.policyType = policyType; }
	public BigDecimal getAmount() { return amount; }
	public void setAmount(BigDecimal amount) { this.amount = amount; }
	public String getCurrency() { return currency; }
	public void setCurrency(String currency) { this.currency = currency; }
	public LocalDate getEffectiveFrom() { return effectiveFrom; }
	public void setEffectiveFrom(LocalDate effectiveFrom) { this.effectiveFrom = effectiveFrom; }
	public LocalDate getEffectiveTo() { return effectiveTo; }
	public void setEffectiveTo(LocalDate effectiveTo) { this.effectiveTo = effectiveTo; }

}
