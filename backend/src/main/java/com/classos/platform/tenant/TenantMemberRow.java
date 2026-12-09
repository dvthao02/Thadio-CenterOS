package com.classos.platform.tenant;

import java.time.OffsetDateTime;
import java.util.UUID;

/** Một thành viên đang hoạt động của trung tâm, đọc từ schema platform. Không bao giờ chứa mật khẩu, token hay bí mật MFA. */
public class TenantMemberRow {

	private UUID userId;
	private String displayName;
	private String email;
	private String phone;
	private String accountStatus;
	private String roles;
	private String customRoles;
	private OffsetDateTime lastSignInAt;
	private boolean hasMfa;
	private int otherTenants;

	public UUID getUserId() { return userId; }
	public void setUserId(UUID userId) { this.userId = userId; }
	public String getDisplayName() { return displayName; }
	public void setDisplayName(String displayName) { this.displayName = displayName; }
	public String getEmail() { return email; }
	public void setEmail(String email) { this.email = email; }
	public String getPhone() { return phone; }
	public void setPhone(String phone) { this.phone = phone; }
	public String getAccountStatus() { return accountStatus; }
	public void setAccountStatus(String accountStatus) { this.accountStatus = accountStatus; }
	public String getRoles() { return roles; }
	public void setRoles(String roles) { this.roles = roles; }
	public String getCustomRoles() { return customRoles; }
	public void setCustomRoles(String customRoles) { this.customRoles = customRoles; }
	public OffsetDateTime getLastSignInAt() { return lastSignInAt; }
	public void setLastSignInAt(OffsetDateTime lastSignInAt) { this.lastSignInAt = lastSignInAt; }
	public boolean isHasMfa() { return hasMfa; }
	public void setHasMfa(boolean hasMfa) { this.hasMfa = hasMfa; }
	public int getOtherTenants() { return otherTenants; }
	public void setOtherTenants(int otherTenants) { this.otherTenants = otherTenants; }

}
