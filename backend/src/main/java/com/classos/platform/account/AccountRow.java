package com.classos.platform.account;

import java.time.OffsetDateTime;
import java.util.UUID;

/** Một tài khoản cho màn quản trị (MyBatis nạp qua setter). Không có mật khẩu, token hay bí mật MFA. */
public class AccountRow {

	private UUID id;
	private String displayName;
	private String email;
	private String phone;
	private String status;
	private OffsetDateTime createdAt;
	private OffsetDateTime lastSignInAt;
	private boolean hasMfa;
	private boolean hasPlatformRole;
	private boolean fullAdmin;
	private int tenantCount;
	private int activeSessionCount;

	public boolean isFullAdmin() {
		return fullAdmin;
	}

	public void setFullAdmin(boolean fullAdmin) {
		this.fullAdmin = fullAdmin;
	}

	public UUID getId() {
		return id;
	}

	public void setId(UUID id) {
		this.id = id;
	}

	public String getDisplayName() {
		return displayName;
	}

	public void setDisplayName(String displayName) {
		this.displayName = displayName;
	}

	public String getEmail() {
		return email;
	}

	public void setEmail(String email) {
		this.email = email;
	}

	public String getPhone() {
		return phone;
	}

	public void setPhone(String phone) {
		this.phone = phone;
	}

	public String getStatus() {
		return status;
	}

	public void setStatus(String status) {
		this.status = status;
	}

	public OffsetDateTime getCreatedAt() {
		return createdAt;
	}

	public void setCreatedAt(OffsetDateTime createdAt) {
		this.createdAt = createdAt;
	}

	public OffsetDateTime getLastSignInAt() {
		return lastSignInAt;
	}

	public void setLastSignInAt(OffsetDateTime lastSignInAt) {
		this.lastSignInAt = lastSignInAt;
	}

	public boolean isHasMfa() {
		return hasMfa;
	}

	public void setHasMfa(boolean hasMfa) {
		this.hasMfa = hasMfa;
	}

	public boolean isHasPlatformRole() {
		return hasPlatformRole;
	}

	public void setHasPlatformRole(boolean hasPlatformRole) {
		this.hasPlatformRole = hasPlatformRole;
	}

	public int getTenantCount() {
		return tenantCount;
	}

	public void setTenantCount(int tenantCount) {
		this.tenantCount = tenantCount;
	}

	public int getActiveSessionCount() {
		return activeSessionCount;
	}

	public void setActiveSessionCount(int activeSessionCount) {
		this.activeSessionCount = activeSessionCount;
	}

}
