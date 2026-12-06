package com.classos.management.fee;

import java.time.LocalDate;

/** Ghi danh đã khóa dòng (FOR UPDATE) khi gán chính sách. Lớp có setter vì MyBatis nạp qua setter. */
public class EnrollmentRef {

	private String status;
	private LocalDate effectiveFrom;
	private LocalDate effectiveTo;

	public String getStatus() { return status; }
	public void setStatus(String status) { this.status = status; }
	public LocalDate getEffectiveFrom() { return effectiveFrom; }
	public void setEffectiveFrom(LocalDate effectiveFrom) { this.effectiveFrom = effectiveFrom; }
	public LocalDate getEffectiveTo() { return effectiveTo; }
	public void setEffectiveTo(LocalDate effectiveTo) { this.effectiveTo = effectiveTo; }

}
