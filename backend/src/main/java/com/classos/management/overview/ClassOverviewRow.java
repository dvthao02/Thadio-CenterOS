package com.classos.management.overview;

import java.time.OffsetDateTime;
import java.util.UUID;

/** Một lớp kèm số liệu gộp. Lớp có setter vì MyBatis nạp qua setter. */
public class ClassOverviewRow {

	private UUID id;
	private String name;
	private String subject;
	private String status;
	private int studentCount;
	private int pendingSessionCount;
	private UUID nextSessionId;
	private OffsetDateTime nextStartsAt;
	private OffsetDateTime nextEndsAt;
	private UUID pendingSessionId;
	private OffsetDateTime pendingStartsAt;
	private OffsetDateTime pendingEndsAt;

	public UUID getId() { return id; }
	public void setId(UUID id) { this.id = id; }
	public String getName() { return name; }
	public void setName(String name) { this.name = name; }
	public String getSubject() { return subject; }
	public void setSubject(String subject) { this.subject = subject; }
	public String getStatus() { return status; }
	public void setStatus(String status) { this.status = status; }
	public int getStudentCount() { return studentCount; }
	public void setStudentCount(int studentCount) { this.studentCount = studentCount; }
	public int getPendingSessionCount() { return pendingSessionCount; }
	public void setPendingSessionCount(int pendingSessionCount) { this.pendingSessionCount = pendingSessionCount; }
	public UUID getNextSessionId() { return nextSessionId; }
	public void setNextSessionId(UUID nextSessionId) { this.nextSessionId = nextSessionId; }
	public OffsetDateTime getNextStartsAt() { return nextStartsAt; }
	public void setNextStartsAt(OffsetDateTime nextStartsAt) { this.nextStartsAt = nextStartsAt; }
	public OffsetDateTime getNextEndsAt() { return nextEndsAt; }
	public void setNextEndsAt(OffsetDateTime nextEndsAt) { this.nextEndsAt = nextEndsAt; }
	public UUID getPendingSessionId() { return pendingSessionId; }
	public void setPendingSessionId(UUID pendingSessionId) { this.pendingSessionId = pendingSessionId; }
	public OffsetDateTime getPendingStartsAt() { return pendingStartsAt; }
	public void setPendingStartsAt(OffsetDateTime pendingStartsAt) { this.pendingStartsAt = pendingStartsAt; }
	public OffsetDateTime getPendingEndsAt() { return pendingEndsAt; }
	public void setPendingEndsAt(OffsetDateTime pendingEndsAt) { this.pendingEndsAt = pendingEndsAt; }

}
