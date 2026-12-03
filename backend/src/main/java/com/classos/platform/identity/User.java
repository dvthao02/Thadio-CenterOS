package com.classos.platform.identity;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Bản ghi {@code platform.users}. Lớp có setter vì MyBatis nạp dữ liệu qua setter.
 * Mật khẩu nằm ở bảng riêng ({@link Credential}) để không vô tình lọt vào DTO hay log.
 */
public class User {

	private UUID id;
	private String email;
	private String phoneE164;
	private String displayName;
	private UserStatus status;
	private OffsetDateTime createdAt;
	private OffsetDateTime updatedAt;
	private long version;

	public UUID getId() {
		return id;
	}

	public void setId(UUID id) {
		this.id = id;
	}

	public String getEmail() {
		return email;
	}

	public void setEmail(String email) {
		this.email = email;
	}

	public String getPhoneE164() {
		return phoneE164;
	}

	public void setPhoneE164(String phoneE164) {
		this.phoneE164 = phoneE164;
	}

	public String getDisplayName() {
		return displayName;
	}

	public void setDisplayName(String displayName) {
		this.displayName = displayName;
	}

	public UserStatus getStatus() {
		return status;
	}

	public void setStatus(UserStatus status) {
		this.status = status;
	}

	public OffsetDateTime getCreatedAt() {
		return createdAt;
	}

	public void setCreatedAt(OffsetDateTime createdAt) {
		this.createdAt = createdAt;
	}

	public OffsetDateTime getUpdatedAt() {
		return updatedAt;
	}

	public void setUpdatedAt(OffsetDateTime updatedAt) {
		this.updatedAt = updatedAt;
	}

	public long getVersion() {
		return version;
	}

	public void setVersion(long version) {
		this.version = version;
	}

}
