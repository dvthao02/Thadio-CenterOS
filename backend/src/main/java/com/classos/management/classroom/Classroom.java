package com.classos.management.classroom;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

/** Lớp học trong schema tenant (bảng {@code classes}; "class" là từ khóa Java nên kiểu tên là Classroom). */
public class Classroom {

	private UUID id;
	private UUID branchId;
	private String name;
	private String subject;
	private ClassStatus status;
	private LocalDate startsOn;
	private LocalDate endsOn;
	private OffsetDateTime createdAt;
	private OffsetDateTime updatedAt;
	private long version;

	public UUID getId() { return id; }
	public void setId(UUID id) { this.id = id; }
	public UUID getBranchId() { return branchId; }
	public void setBranchId(UUID branchId) { this.branchId = branchId; }
	public String getName() { return name; }
	public void setName(String name) { this.name = name; }
	public String getSubject() { return subject; }
	public void setSubject(String subject) { this.subject = subject; }
	public ClassStatus getStatus() { return status; }
	public void setStatus(ClassStatus status) { this.status = status; }
	public LocalDate getStartsOn() { return startsOn; }
	public void setStartsOn(LocalDate startsOn) { this.startsOn = startsOn; }
	public LocalDate getEndsOn() { return endsOn; }
	public void setEndsOn(LocalDate endsOn) { this.endsOn = endsOn; }
	public OffsetDateTime getCreatedAt() { return createdAt; }
	public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }
	public OffsetDateTime getUpdatedAt() { return updatedAt; }
	public void setUpdatedAt(OffsetDateTime updatedAt) { this.updatedAt = updatedAt; }
	public long getVersion() { return version; }
	public void setVersion(long version) { this.version = version; }

}
