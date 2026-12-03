package com.classos.platform.identity;

import java.time.OffsetDateTime;
import java.util.UUID;

/** Bản ghi {@code platform.credentials}: băm mật khẩu và bộ đếm đăng nhập sai. Không bao giờ đưa vào DTO hay log. */
public class Credential {

	private UUID userId;
	private String passwordHash;
	private int failedAttempts;
	private OffsetDateTime lockedUntil;
	private OffsetDateTime passwordChangedAt;

	public UUID getUserId() {
		return userId;
	}

	public void setUserId(UUID userId) {
		this.userId = userId;
	}

	public String getPasswordHash() {
		return passwordHash;
	}

	public void setPasswordHash(String passwordHash) {
		this.passwordHash = passwordHash;
	}

	public int getFailedAttempts() {
		return failedAttempts;
	}

	public void setFailedAttempts(int failedAttempts) {
		this.failedAttempts = failedAttempts;
	}

	public OffsetDateTime getLockedUntil() {
		return lockedUntil;
	}

	public void setLockedUntil(OffsetDateTime lockedUntil) {
		this.lockedUntil = lockedUntil;
	}

	public OffsetDateTime getPasswordChangedAt() {
		return passwordChangedAt;
	}

	public void setPasswordChangedAt(OffsetDateTime passwordChangedAt) {
		this.passwordChangedAt = passwordChangedAt;
	}

}
