package com.classos.management.report;

import java.util.UUID;

/** Chuyên cần của một học viên trong một lớp (chỉ buổi đã chốt). Lớp có setter vì MyBatis nạp qua setter. */
public class AttendanceSummaryRow {

	private UUID studentId;
	private String studentName;
	private UUID classId;
	private String className;
	private int present;
	private int late;
	private int absentExcused;
	private int absentUnexcused;

	public UUID getStudentId() { return studentId; }
	public void setStudentId(UUID studentId) { this.studentId = studentId; }
	public String getStudentName() { return studentName; }
	public void setStudentName(String studentName) { this.studentName = studentName; }
	public UUID getClassId() { return classId; }
	public void setClassId(UUID classId) { this.classId = classId; }
	public String getClassName() { return className; }
	public void setClassName(String className) { this.className = className; }
	public int getPresent() { return present; }
	public void setPresent(int present) { this.present = present; }
	public int getLate() { return late; }
	public void setLate(int late) { this.late = late; }
	public int getAbsentExcused() { return absentExcused; }
	public void setAbsentExcused(int absentExcused) { this.absentExcused = absentExcused; }
	public int getAbsentUnexcused() { return absentUnexcused; }
	public void setAbsentUnexcused(int absentUnexcused) { this.absentUnexcused = absentUnexcused; }

}
