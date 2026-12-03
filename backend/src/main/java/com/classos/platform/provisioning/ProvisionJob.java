package com.classos.platform.provisioning;

import java.time.OffsetDateTime;
import java.util.UUID;

/** Bản ghi {@code platform.provision_jobs}. Lớp có setter vì MyBatis nạp dữ liệu qua setter. */
public class ProvisionJob {

	private UUID id;
	private UUID tenantId;
	private ProvisionJobStatus status;
	private int attempts;
	private ProvisionErrorCode errorCode;
	private OffsetDateTime lockedUntil;
	private OffsetDateTime createdAt;
	private OffsetDateTime updatedAt;
	private OffsetDateTime finishedAt;

	public UUID getId() {
		return id;
	}

	public void setId(UUID id) {
		this.id = id;
	}

	public UUID getTenantId() {
		return tenantId;
	}

	public void setTenantId(UUID tenantId) {
		this.tenantId = tenantId;
	}

	public ProvisionJobStatus getStatus() {
		return status;
	}

	public void setStatus(ProvisionJobStatus status) {
		this.status = status;
	}

	public int getAttempts() {
		return attempts;
	}

	public void setAttempts(int attempts) {
		this.attempts = attempts;
	}

	public ProvisionErrorCode getErrorCode() {
		return errorCode;
	}

	public void setErrorCode(ProvisionErrorCode errorCode) {
		this.errorCode = errorCode;
	}

	public OffsetDateTime getLockedUntil() {
		return lockedUntil;
	}

	public void setLockedUntil(OffsetDateTime lockedUntil) {
		this.lockedUntil = lockedUntil;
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

	public OffsetDateTime getFinishedAt() {
		return finishedAt;
	}

	public void setFinishedAt(OffsetDateTime finishedAt) {
		this.finishedAt = finishedAt;
	}

}
