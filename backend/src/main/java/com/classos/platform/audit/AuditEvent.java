package com.classos.platform.audit;

import java.time.OffsetDateTime;
import java.util.UUID;

/** Bản ghi {@code platform.audit_events}. Chỉ chứa id, trạng thái và mã lý do cố định, không có dữ liệu cá nhân. */
public class AuditEvent {

	private UUID id;
	private OffsetDateTime occurredAt;
	private UUID actorUserId;
	private String action;
	private String targetType;
	private UUID targetId;
	private UUID tenantId;
	private String oldValue;
	private String newValue;
	private ReasonCode reason;
	private String traceId;

	public UUID getId() {
		return id;
	}

	public void setId(UUID id) {
		this.id = id;
	}

	public OffsetDateTime getOccurredAt() {
		return occurredAt;
	}

	public void setOccurredAt(OffsetDateTime occurredAt) {
		this.occurredAt = occurredAt;
	}

	public UUID getActorUserId() {
		return actorUserId;
	}

	public void setActorUserId(UUID actorUserId) {
		this.actorUserId = actorUserId;
	}

	public String getAction() {
		return action;
	}

	public void setAction(String action) {
		this.action = action;
	}

	public String getTargetType() {
		return targetType;
	}

	public void setTargetType(String targetType) {
		this.targetType = targetType;
	}

	public UUID getTargetId() {
		return targetId;
	}

	public void setTargetId(UUID targetId) {
		this.targetId = targetId;
	}

	public UUID getTenantId() {
		return tenantId;
	}

	public void setTenantId(UUID tenantId) {
		this.tenantId = tenantId;
	}

	public String getOldValue() {
		return oldValue;
	}

	public void setOldValue(String oldValue) {
		this.oldValue = oldValue;
	}

	public String getNewValue() {
		return newValue;
	}

	public void setNewValue(String newValue) {
		this.newValue = newValue;
	}

	public ReasonCode getReason() {
		return reason;
	}

	public void setReason(ReasonCode reason) {
		this.reason = reason;
	}

	public String getTraceId() {
		return traceId;
	}

	public void setTraceId(String traceId) {
		this.traceId = traceId;
	}

}
