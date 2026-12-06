package com.classos.management.invoice;

import java.time.LocalDate;
import java.util.UUID;

/** Ghi danh của học viên giao với kỳ tính phí. Lớp có setter vì MyBatis nạp qua setter. */
public class EnrollmentFact {

	private UUID enrollmentId;
	private UUID classId;
	private String className;
	private LocalDate effectiveFrom;
	private LocalDate effectiveTo;

	public EnrollmentFact() {
	}

	public EnrollmentFact(UUID enrollmentId, UUID classId, String className, LocalDate effectiveFrom, LocalDate effectiveTo) {
		this.enrollmentId = enrollmentId;
		this.classId = classId;
		this.className = className;
		this.effectiveFrom = effectiveFrom;
		this.effectiveTo = effectiveTo;
	}

	public UUID getEnrollmentId() { return enrollmentId; }
	public void setEnrollmentId(UUID enrollmentId) { this.enrollmentId = enrollmentId; }
	public UUID getClassId() { return classId; }
	public void setClassId(UUID classId) { this.classId = classId; }
	public String getClassName() { return className; }
	public void setClassName(String className) { this.className = className; }
	public LocalDate getEffectiveFrom() { return effectiveFrom; }
	public void setEffectiveFrom(LocalDate effectiveFrom) { this.effectiveFrom = effectiveFrom; }
	public LocalDate getEffectiveTo() { return effectiveTo; }
	public void setEffectiveTo(LocalDate effectiveTo) { this.effectiveTo = effectiveTo; }

}
