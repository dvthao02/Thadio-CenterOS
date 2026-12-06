package com.classos.management.invoice;

import java.time.LocalDate;
import java.util.UUID;

import com.classos.management.attendance.AttendanceStatus;

/** Một lần điểm danh của buổi ĐÃ CHỐT trong kỳ. Lớp có setter vì MyBatis nạp qua setter. */
public class SessionFact {

	private UUID enrollmentId;
	private UUID sessionId;
	private LocalDate sessionDate;
	private AttendanceStatus status;

	public SessionFact() {
	}

	public SessionFact(UUID enrollmentId, UUID sessionId, LocalDate sessionDate, AttendanceStatus status) {
		this.enrollmentId = enrollmentId;
		this.sessionId = sessionId;
		this.sessionDate = sessionDate;
		this.status = status;
	}

	public UUID getEnrollmentId() { return enrollmentId; }
	public void setEnrollmentId(UUID enrollmentId) { this.enrollmentId = enrollmentId; }
	public UUID getSessionId() { return sessionId; }
	public void setSessionId(UUID sessionId) { this.sessionId = sessionId; }
	public LocalDate getSessionDate() { return sessionDate; }
	public void setSessionDate(LocalDate sessionDate) { this.sessionDate = sessionDate; }
	public AttendanceStatus getStatus() { return status; }
	public void setStatus(AttendanceStatus status) { this.status = status; }

}
