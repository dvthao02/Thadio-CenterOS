package com.classos.management.attendance;

import java.time.OffsetDateTime;
import java.util.UUID;

/** Một dòng danh sách điểm danh: ghi danh còn hiệu lực trong ngày học, kèm bản điểm danh nếu đã có. Lớp có setter vì MyBatis nạp qua setter. */
public class AttendanceItem {

	private UUID enrollmentId;
	private UUID studentId;
	private String studentName;
	private AttendanceStatus status;
	private String note;
	private OffsetDateTime markedAt;
	private UUID markedBy;

	public UUID getEnrollmentId() { return enrollmentId; }
	public void setEnrollmentId(UUID enrollmentId) { this.enrollmentId = enrollmentId; }
	public UUID getStudentId() { return studentId; }
	public void setStudentId(UUID studentId) { this.studentId = studentId; }
	public String getStudentName() { return studentName; }
	public void setStudentName(String studentName) { this.studentName = studentName; }
	public AttendanceStatus getStatus() { return status; }
	public void setStatus(AttendanceStatus status) { this.status = status; }
	public String getNote() { return note; }
	public void setNote(String note) { this.note = note; }
	public OffsetDateTime getMarkedAt() { return markedAt; }
	public void setMarkedAt(OffsetDateTime markedAt) { this.markedAt = markedAt; }
	public UUID getMarkedBy() { return markedBy; }
	public void setMarkedBy(UUID markedBy) { this.markedBy = markedBy; }

}
