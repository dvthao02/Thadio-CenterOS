package com.classos.platform.identity;

import java.time.OffsetDateTime;
import java.util.UUID;

/** Bản ghi {@code platform.sessions}. {@code tokenHash} là SHA-256 của token trong cookie; token thô không được lưu. */
public class UserSession {

	private UUID id;
	private UUID userId;
	private byte[] tokenHash;
	private OffsetDateTime createdAt;
	private OffsetDateTime lastSeenAt;
	private OffsetDateTime expiresAt;
	private OffsetDateTime absoluteExpiresAt;
	private OffsetDateTime revokedAt;

	public UUID getId() {
		return id;
	}

	public void setId(UUID id) {
		this.id = id;
	}

	public UUID getUserId() {
		return userId;
	}

	public void setUserId(UUID userId) {
		this.userId = userId;
	}

	public byte[] getTokenHash() {
		return tokenHash;
	}

	public void setTokenHash(byte[] tokenHash) {
		this.tokenHash = tokenHash;
	}

	public OffsetDateTime getCreatedAt() {
		return createdAt;
	}

	public void setCreatedAt(OffsetDateTime createdAt) {
		this.createdAt = createdAt;
	}

	public OffsetDateTime getLastSeenAt() {
		return lastSeenAt;
	}

	public void setLastSeenAt(OffsetDateTime lastSeenAt) {
		this.lastSeenAt = lastSeenAt;
	}

	public OffsetDateTime getExpiresAt() {
		return expiresAt;
	}

	public void setExpiresAt(OffsetDateTime expiresAt) {
		this.expiresAt = expiresAt;
	}

	public OffsetDateTime getAbsoluteExpiresAt() {
		return absoluteExpiresAt;
	}

	public void setAbsoluteExpiresAt(OffsetDateTime absoluteExpiresAt) {
		this.absoluteExpiresAt = absoluteExpiresAt;
	}

	public OffsetDateTime getRevokedAt() {
		return revokedAt;
	}

	public void setRevokedAt(OffsetDateTime revokedAt) {
		this.revokedAt = revokedAt;
	}

}
