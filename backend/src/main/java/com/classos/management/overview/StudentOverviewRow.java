package com.classos.management.overview;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

/** Một học viên kèm người giám hộ chính và số còn phải thu (chỉ nạp khi người gọi được xem). */
public class StudentOverviewRow {

	private UUID id;
	private String fullName;
	private LocalDate birthDate;
	private String phone;
	private String status;
	private String guardianName;
	private String guardianPhone;
	private String guardianRelationship;
	private BigDecimal outstandingAmount;

	public UUID getId() { return id; }
	public void setId(UUID id) { this.id = id; }
	public String getFullName() { return fullName; }
	public void setFullName(String fullName) { this.fullName = fullName; }
	public LocalDate getBirthDate() { return birthDate; }
	public void setBirthDate(LocalDate birthDate) { this.birthDate = birthDate; }
	public String getPhone() { return phone; }
	public void setPhone(String phone) { this.phone = phone; }
	public String getStatus() { return status; }
	public void setStatus(String status) { this.status = status; }
	public String getGuardianName() { return guardianName; }
	public void setGuardianName(String guardianName) { this.guardianName = guardianName; }
	public String getGuardianPhone() { return guardianPhone; }
	public void setGuardianPhone(String guardianPhone) { this.guardianPhone = guardianPhone; }
	public String getGuardianRelationship() { return guardianRelationship; }
	public void setGuardianRelationship(String guardianRelationship) { this.guardianRelationship = guardianRelationship; }
	public BigDecimal getOutstandingAmount() { return outstandingAmount; }
	public void setOutstandingAmount(BigDecimal outstandingAmount) { this.outstandingAmount = outstandingAmount; }

}
