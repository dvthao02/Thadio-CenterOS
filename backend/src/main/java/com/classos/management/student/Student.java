package com.classos.management.student;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

import com.classos.management.shared.RecordStatus;

/** Hồ sơ học viên trong schema tenant. */
public class Student {

	private UUID id;
	private String fullName;
	private LocalDate birthDate;
	private String phone;
	private String email;
	private String note;
	private RecordStatus status;
	private OffsetDateTime createdAt;
	private OffsetDateTime updatedAt;
	private long version;

	public UUID getId() { return id; }
	public void setId(UUID id) { this.id = id; }
	public String getFullName() { return fullName; }
	public void setFullName(String fullName) { this.fullName = fullName; }
	public LocalDate getBirthDate() { return birthDate; }
	public void setBirthDate(LocalDate birthDate) { this.birthDate = birthDate; }
	public String getPhone() { return phone; }
	public void setPhone(String phone) { this.phone = phone; }
	public String getEmail() { return email; }
	public void setEmail(String email) { this.email = email; }
	public String getNote() { return note; }
	public void setNote(String note) { this.note = note; }
	public RecordStatus getStatus() { return status; }
	public void setStatus(RecordStatus status) { this.status = status; }
	public OffsetDateTime getCreatedAt() { return createdAt; }
	public void setCreatedAt(OffsetDateTime createdAt) { this.createdAt = createdAt; }
	public OffsetDateTime getUpdatedAt() { return updatedAt; }
	public void setUpdatedAt(OffsetDateTime updatedAt) { this.updatedAt = updatedAt; }
	public long getVersion() { return version; }
	public void setVersion(long version) { this.version = version; }

}
