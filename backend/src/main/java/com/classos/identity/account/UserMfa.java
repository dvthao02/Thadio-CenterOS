package com.classos.identity.account;

import java.time.OffsetDateTime;
import java.util.UUID;

/** Bản ghi {@code platform.user_mfa}. Bí mật luôn ở dạng đã mã hóa; không bao giờ đưa vào DTO hay log. */
public class UserMfa {

	private UUID userId;
	private String secretCipher;
	private OffsetDateTime confirmedAt;
	private long lastUsedStep;

	public UUID getUserId() {
		return userId;
	}

	public void setUserId(UUID userId) {
		this.userId = userId;
	}

	public String getSecretCipher() {
		return secretCipher;
	}

	public void setSecretCipher(String secretCipher) {
		this.secretCipher = secretCipher;
	}

	public OffsetDateTime getConfirmedAt() {
		return confirmedAt;
	}

	public void setConfirmedAt(OffsetDateTime confirmedAt) {
		this.confirmedAt = confirmedAt;
	}

	public long getLastUsedStep() {
		return lastUsedStep;
	}

	public void setLastUsedStep(long lastUsedStep) {
		this.lastUsedStep = lastUsedStep;
	}

	public boolean isConfirmed() {
		return confirmedAt != null;
	}

}
