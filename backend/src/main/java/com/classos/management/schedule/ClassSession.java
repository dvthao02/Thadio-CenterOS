package com.classos.management.schedule;

import java.time.OffsetDateTime;
import java.util.UUID;

/** Bản ghi {@code class_sessions} kèm tên lớp. Lớp có setter vì MyBatis nạp qua setter. */
public class ClassSession {

	private UUID id;
	private UUID classId;
	private String className;
	private OffsetDateTime startsAt;
	private OffsetDateTime endsAt;
	private ClassSessionStatus status;
	private String note;
	private String cancelReason;
	private OffsetDateTime createdAt;
	private long version;

	public UUID getId() { return id; }
	public void setId(UUID id) { this.id = id; }
	public UUID getClassId() { return classId; }
	public void setClassId(UUID classId) { this.classId = classId; }
	public String getClassName() { return className; }
	public void setClassName(String className) { this.className = className; }
	public OffsetDateTime getStartsAt() { return startsAt; }
	public void setStartsAt(OffsetDateTime startsAt) { this.startsAt = startsAt; }
	public OffsetDateTime getEndsAt() { return endsAt; }
	public void setEndsAt(OffsetDateTime endsAt) { this.endsAt = endsAt; }
	public ClassSessionStatus getStatus() { return status; }
	public void setStatus(ClassSessionStatus status) { this.status = status; }
	public String getNote() { return note; }
	public void setNote(String note) { this.note = note; }
	public String getCancelReason() { return cancelReason; }
	public void setCancelReason(String cancelReason) { this.cancelReason = cancelReason; }
	public OffsetDateTime getCreatedAt() { return createdAt; }
	public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }
	public long getVersion() { return version; }
	public void setVersion(long version) { this.version = version; }

}
