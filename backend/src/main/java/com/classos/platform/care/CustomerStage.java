package com.classos.platform.care;

import java.time.OffsetDateTime;

import com.classos.tenancy.TenantUsage;

/** Trung tâm đang đứng ở đâu. Thứ tự khai báo là thứ tự ưu tiên gọi hỏi thăm; mỗi trung tâm nhận tình trạng đầu tiên đúng. */
public enum CustomerStage {

	UNREADABLE, NOT_SIGNED_IN, NO_DATA, DORMANT, NO_ATTENDANCE, NO_INVOICE, HEALTHY;

	static final int DORMANT_DAYS = 14;

	static CustomerStage of(TenantUsage.Activity activity, OffsetDateTime lastStaffSignInAt, OffsetDateTime now) {
		if (activity == null) {
			return UNREADABLE;
		}
		if (lastStaffSignInAt == null) {
			return NOT_SIGNED_IN;
		}
		if (activity.activeStudents() == 0 || activity.activeClasses() == 0) {
			return NO_DATA;
		}
		if (lastStaffSignInAt.isBefore(now.minusDays(DORMANT_DAYS))) {
			return DORMANT;
		}
		if (activity.completedSessions() == 0) {
			return NO_ATTENDANCE;
		}
		return activity.issuedInvoices() == 0 ? NO_INVOICE : HEALTHY;
	}

}
