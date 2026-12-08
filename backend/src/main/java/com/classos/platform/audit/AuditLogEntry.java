package com.classos.platform.audit;

import java.time.OffsetDateTime;
import java.util.UUID;

/** Một dòng nhật ký kèm tên để đọc được (MyBatis nạp qua setter). Chỉ tên, không email hay số điện thoại. */
public class AuditLogEntry {

	private UUID id;
	private OffsetDateTime occurredAt;
	private String action;
	private UUID actorUserId;
	private String actorName;
	private UUID subjectUserId;
	private String subjectName;
	private UUID tenantId;
	private String tenantName;
	private String oldValue;
	private String newValue;
	private String reason;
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

	public String getAction() {
		return action;
	}

	public void setAction(String action) {
		this.action = action;
	}

	public UUID getActorUserId() {
		return actorUserId;
	}

	public void setActorUserId(UUID actorUserId) {
		this.actorUserId = actorUserId;
	}

	public String getActorName() {
		return actorName;
	}

	public void setActorName(String actorName) {
		this.actorName = actorName;
	}

	public UUID getSubjectUserId() {
		return subjectUserId;
	}

	public void setSubjectUserId(UUID subjectUserId) {
		this.subjectUserId = subjectUserId;
	}

	public String getSubjectName() {
		return subjectName;
	}

	public void setSubjectName(String subjectName) {
		this.subjectName = subjectName;
	}

	public UUID getTenantId() {
		return tenantId;
	}

	public void setTenantId(UUID tenantId) {
		this.tenantId = tenantId;
	}

	public String getTenantName() {
		return tenantName;
	}

	public void setTenantName(String tenantName) {
		this.tenantName = tenantName;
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

	public String getReason() {
		return reason;
	}

	public void setReason(String reason) {
		this.reason = reason;
	}

	public String getTraceId() {
		return traceId;
	}

	public void setTraceId(String traceId) {
		this.traceId = traceId;
	}

}
