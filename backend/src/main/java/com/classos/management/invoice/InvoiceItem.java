package com.classos.management.invoice;

import java.math.BigDecimal;
import java.util.UUID;

/** Dòng hóa đơn (snapshot). Lớp có setter vì MyBatis nạp qua setter. */
public class InvoiceItem {

	private UUID id;
	private InvoiceItemType itemType;
	private UUID enrollmentId;
	private UUID classId;
	private String className;
	private UUID feePolicyId;
	private String policyName;
	private String description;
	private int quantity;
	private BigDecimal unitAmount;
	private BigDecimal amount;

	public UUID getId() { return id; }
	public void setId(UUID id) { this.id = id; }
	public InvoiceItemType getItemType() { return itemType; }
	public void setItemType(InvoiceItemType itemType) { this.itemType = itemType; }
	public UUID getEnrollmentId() { return enrollmentId; }
	public void setEnrollmentId(UUID enrollmentId) { this.enrollmentId = enrollmentId; }
	public UUID getClassId() { return classId; }
	public void setClassId(UUID classId) { this.classId = classId; }
	public String getClassName() { return className; }
	public void setClassName(String className) { this.className = className; }
	public UUID getFeePolicyId() { return feePolicyId; }
	public void setFeePolicyId(UUID feePolicyId) { this.feePolicyId = feePolicyId; }
	public String getPolicyName() { return policyName; }
	public void setPolicyName(String policyName) { this.policyName = policyName; }
	public String getDescription() { return description; }
	public void setDescription(String description) { this.description = description; }
	public int getQuantity() { return quantity; }
	public void setQuantity(int quantity) { this.quantity = quantity; }
	public BigDecimal getUnitAmount() { return unitAmount; }
	public void setUnitAmount(BigDecimal unitAmount) { this.unitAmount = unitAmount; }
	public BigDecimal getAmount() { return amount; }
	public void setAmount(BigDecimal amount) { this.amount = amount; }

}
