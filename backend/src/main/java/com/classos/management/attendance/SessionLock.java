package com.classos.management.attendance;

import java.time.OffsetDateTime;

import com.classos.management.classroom.ClassStatus;
import com.classos.management.schedule.ClassSessionStatus;

/** Trạng thái buổi học và lớp tại thời điểm đọc (khi khóa thì là bản đã khóa). Lớp có setter vì MyBatis nạp qua setter. */
public class SessionLock {

	private ClassSessionStatus status;
	private OffsetDateTime startsAt;
	private OffsetDateTime endsAt;
	private ClassStatus classStatus;

	public ClassSessionStatus getStatus() { return status; }
	public void setStatus(ClassSessionStatus status) { this.status = status; }
	public OffsetDateTime getStartsAt() { return startsAt; }
	public void setStartsAt(OffsetDateTime startsAt) { this.startsAt = startsAt; }
	public OffsetDateTime getEndsAt() { return endsAt; }
	public void setEndsAt(OffsetDateTime endsAt) { this.endsAt = endsAt; }
	public ClassStatus getClassStatus() { return classStatus; }
	public void setClassStatus(ClassStatus classStatus) { this.classStatus = classStatus; }

}
