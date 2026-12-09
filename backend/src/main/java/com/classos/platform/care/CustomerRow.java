package com.classos.platform.care;

import java.time.OffsetDateTime;
import java.util.UUID;

/** Trung tâm đang hoạt động kèm liên hệ và lần nhân sự đăng nhập gần nhất. */
public class CustomerRow {

	private UUID tenantId;
	private String name;
	private OffsetDateTime createdAt;
	private String contactName;
	private String contactPhone;
	private OffsetDateTime lastStaffSignInAt;

	public UUID getTenantId() { return tenantId; }
	public void setTenantId(UUID tenantId) { this.tenantId = tenantId; }
	public String getName() { return name; }
	public void setName(String name) { this.name = name; }
	public OffsetDateTime getCreatedAt() { return createdAt; }
	public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }
	public String getContactName() { return contactName; }
	public void setContactName(String contactName) { this.contactName = contactName; }
	public String getContactPhone() { return contactPhone; }
	public void setContactPhone(String contactPhone) { this.contactPhone = contactPhone; }
	public OffsetDateTime getLastStaffSignInAt() { return lastStaffSignInAt; }
	public void setLastStaffSignInAt(OffsetDateTime lastStaffSignInAt) { this.lastStaffSignInAt = lastStaffSignInAt; }

}
