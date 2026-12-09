package com.classos.platform.care;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public final class CareResponses {

	private CareResponses() {
	}

	public record Note(UUID id, UUID tenantId, String tenantName, String contactName, String contactPhone, String body, LocalDate followUpOn,
			OffsetDateTime doneAt, String createdByName, OffsetDateTime createdAt) {
	}

	/** Lịch hẹn đã đến ngày mà chưa làm; {@code total} có thể lớn hơn số dòng trả về. */
	public record Due(List<Note> items, long total) {
	}

	/** Một trung tâm đang hoạt động; các số đếm null khi không đọc được dữ liệu của trung tâm. */
	public record Customer(UUID tenantId, String name, OffsetDateTime createdAt, String contactName, String contactPhone,
			OffsetDateTime lastStaffSignInAt, Long activeStudents, Long activeClasses, Long completedSessions, Long issuedInvoices, CustomerStage stage) {
	}

	/** Xếp trung tâm cần chú ý lên trước; {@code isTruncated} khi còn trung tâm ngoài danh sách. */
	public record Customers(List<Customer> items, boolean isTruncated) {
	}

	/** {@code activeStudents} null khi trung tâm không hoạt động hoặc không đọc được; {@code studentLimit} null = không giới hạn. */
	public record Usage(Long activeStudents, Integer studentLimit, String planName, long activeMembers, OffsetDateTime lastSignInAt) {
	}

}
