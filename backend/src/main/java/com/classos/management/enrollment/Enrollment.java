package com.classos.management.enrollment;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

/** Ghi danh của một học viên vào một lớp (kèm tên học viên khi đọc từ join). */
public class Enrollment {

	private UUID id;
	private UUID studentId;
	private String studentName;
	private UUID classId;
	private LocalDate effectiveFrom;
	private LocalDate effectiveTo;
	private EnrollmentStatus status;
	private OffsetDateTime createdAt;
	private long version;

	public UUID getId() { return id; }
	public void setId(UUID id) { this.id = id; }
	public UUID getStudentId() { return studentId; }
	public void setStudentId(UUID studentId) { this.studentId = studentId; }
	public String getStudentName() { return studentName; }
	public void setStudentName(String studentName) { this.studentName = studentName; }
	public UUID getClassId() { return classId; }
	public void setClassId(UUID classId) { this.classId = classId; }
	public LocalDate getEffectiveFrom() { return effectiveFrom; }
	public void setEffectiveFrom(LocalDate effectiveFrom) { this.effectiveFrom = effectiveFrom; }
	public LocalDate getEffectiveTo() { return effectiveTo; }
	public void setEffectiveTo(LocalDate effectiveTo) { this.effectiveTo = effectiveTo; }
	public EnrollmentStatus getStatus() { return status; }
	public void setStatus(EnrollmentStatus status) { this.status = status; }
	public OffsetDateTime getCreatedAt() { return createdAt; }
	public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }
	public long getVersion() { return version; }
	public void setVersion(long version) { this.version = version; }

}
