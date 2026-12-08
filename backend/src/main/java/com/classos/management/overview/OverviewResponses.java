package com.classos.management.overview;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

/** Dữ liệu gộp cho màn danh sách. Trường người gọi không có quyền xem được trả {@code null}, không trả giá trị thay thế. */
public final class OverviewResponses {

	private OverviewResponses() {
	}

	public record SessionSlot(UUID id, LocalDate date, LocalTime startTime, LocalTime endTime) {
	}

	/**
	 * @param teacherNames        {@code null} khi không có quyền xem giáo viên
	 * @param nextSession         buổi chưa chốt gần nhất từ hôm nay trở đi
	 * @param pendingSessionCount số buổi của các ngày trước còn chưa chốt (cũng chưa hủy)
	 * @param oldestPendingSession buổi cũ nhất trong số đó, để mở thẳng màn điểm danh
	 */
	public record ClassCard(UUID id, String name, String subject, String status, int studentCount, List<String> teacherNames,
			SessionSlot nextSession, int pendingSessionCount, SessionSlot oldestPendingSession) {
	}

	public record ClassRef(UUID id, String name) {
	}

	public record GuardianContact(String fullName, String phone, String relationship) {
	}

	/**
	 * @param guardian          người giám hộ chính (hoặc liên kết đầu tiên); {@code null} khi chưa có hoặc không có quyền xem
	 * @param outstandingAmount còn phải thu, chuỗi số nguyên đồng; {@code null} khi không có quyền xem học phí
	 */
	public record StudentCard(UUID id, String fullName, LocalDate birthDate, String phone, String status, List<ClassRef> classes,
			GuardianContact guardian, String outstandingAmount) {
	}

}
