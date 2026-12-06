package com.classos.management.classroom;

import java.time.OffsetDateTime;
import java.util.UUID;

/** Giáo viên được phân công cho lớp (đọc từ join với {@code teachers}). */
public class ClassTeacher {

	private UUID teacherId;
	private String fullName;
	private ClassTeacherStatus status;
	private OffsetDateTime assignedAt;
	private OffsetDateTime removedAt;

	public UUID getTeacherId() { return teacherId; }
	public void setTeacherId(UUID teacherId) { this.teacherId = teacherId; }
	public String getFullName() { return fullName; }
	public void setFullName(String fullName) { this.fullName = fullName; }
	public ClassTeacherStatus getStatus() { return status; }
	public void setStatus(ClassTeacherStatus status) { this.status = status; }
	public OffsetDateTime getAssignedAt() { return assignedAt; }
	public void setAssignedAt(OffsetDateTime assignedAt) { this.assignedAt = assignedAt; }
	public OffsetDateTime getRemovedAt() { return removedAt; }
	public void setRemovedAt(OffsetDateTime removedAt) { this.removedAt = removedAt; }

}
