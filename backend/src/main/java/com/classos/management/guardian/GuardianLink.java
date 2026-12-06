package com.classos.management.guardian;

import java.time.OffsetDateTime;
import java.util.UUID;

/** Liên kết học viên – người giám hộ kèm thông tin liên hệ của người giám hộ (đọc từ join). */
public class GuardianLink {

	private UUID guardianId;
	private String fullName;
	private String phone;
	private String email;
	private GuardianRelationship relationship;
	private boolean isPrimary;
	private GuardianLinkStatus status;
	private OffsetDateTime createdAt;
	private OffsetDateTime revokedAt;

	public UUID getGuardianId() { return guardianId; }
	public void setGuardianId(UUID guardianId) { this.guardianId = guardianId; }
	public String getFullName() { return fullName; }
	public void setFullName(String fullName) { this.fullName = fullName; }
	public String getPhone() { return phone; }
	public void setPhone(String phone) { this.phone = phone; }
	public String getEmail() { return email; }
	public void setEmail(String email) { this.email = email; }
	public GuardianRelationship getRelationship() { return relationship; }
	public void setRelationship(GuardianRelationship relationship) { this.relationship = relationship; }
	public boolean getIsPrimary() { return isPrimary; }
	public void setIsPrimary(boolean isPrimary) { this.isPrimary = isPrimary; }
	public GuardianLinkStatus getStatus() { return status; }
	public void setStatus(GuardianLinkStatus status) { this.status = status; }
	public OffsetDateTime getCreatedAt() { return createdAt; }
	public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }
	public OffsetDateTime getRevokedAt() { return revokedAt; }
	public void setRevokedAt(OffsetDateTime revokedAt) { this.revokedAt = revokedAt; }

}
