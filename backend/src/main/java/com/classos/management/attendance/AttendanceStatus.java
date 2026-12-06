package com.classos.management.attendance;

/**
 * Trạng thái điểm danh (AGENTS.md §5.3). Quy tắc tính phí theo buổi (Q2, theo ủy quyền PO): PRESENT, LATE, ABSENT_UNEXCUSED tính phí;
 * ABSENT_EXCUSED không tính. Chưa có bản ghi nghĩa là chưa điểm danh, KHÔNG phải vắng.
 */
public enum AttendanceStatus {
	PRESENT(true), ABSENT_EXCUSED(false), ABSENT_UNEXCUSED(true), LATE(true);

	private final boolean billable;

	AttendanceStatus(boolean billable) {
		this.billable = billable;
	}

	public boolean isBillable() {
		return billable;
	}
}
