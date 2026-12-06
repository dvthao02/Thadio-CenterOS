package com.classos.management.invoice;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import com.classos.management.fee.FeePolicyType;

/** Chính sách học phí áp dụng cho một ghi danh trong một khoảng ngày (mức giá là mức bất biến của chính sách). Lớp có setter vì MyBatis nạp qua setter. */
public class PolicyFact {

	private UUID enrollmentId;
	private UUID feePolicyId;
	private String policyName;
	private FeePolicyType policyType;
	private BigDecimal amount;
	private LocalDate effectiveFrom;
	private LocalDate effectiveTo;

	public PolicyFact() {
	}

	public PolicyFact(UUID enrollmentId, UUID feePolicyId, String policyName, FeePolicyType policyType, BigDecimal amount,
			LocalDate effectiveFrom, LocalDate effectiveTo) {
		this.enrollmentId = enrollmentId;
		this.feePolicyId = feePolicyId;
		this.policyName = policyName;
		this.policyType = policyType;
		this.amount = amount;
		this.effectiveFrom = effectiveFrom;
		this.effectiveTo = effectiveTo;
	}

	public UUID getEnrollmentId() { return enrollmentId; }
	public void setEnrollmentId(UUID enrollmentId) { this.enrollmentId = enrollmentId; }
	public UUID getFeePolicyId() { return feePolicyId; }
	public void setFeePolicyId(UUID feePolicyId) { this.feePolicyId = feePolicyId; }
	public String getPolicyName() { return policyName; }
	public void setPolicyName(String policyName) { this.policyName = policyName; }
	public FeePolicyType getPolicyType() { return policyType; }
	public void setPolicyType(FeePolicyType policyType) { this.policyType = policyType; }
	public BigDecimal getAmount() { return amount; }
	public void setAmount(BigDecimal amount) { this.amount = amount; }
	public LocalDate getEffectiveFrom() { return effectiveFrom; }
	public void setEffectiveFrom(LocalDate effectiveFrom) { this.effectiveFrom = effectiveFrom; }
	public LocalDate getEffectiveTo() { return effectiveTo; }
	public void setEffectiveTo(LocalDate effectiveTo) { this.effectiveTo = effectiveTo; }

	boolean covers(LocalDate date) {
		return !date.isBefore(effectiveFrom) && (effectiveTo == null || !date.isAfter(effectiveTo));
	}

}
