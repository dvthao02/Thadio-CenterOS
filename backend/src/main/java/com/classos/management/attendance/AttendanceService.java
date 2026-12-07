package com.classos.management.attendance;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.classos.common.error.ApiException;
import com.classos.common.error.ErrorCode;
import com.classos.identity.access.AccessContext;
import com.classos.management.attendance.MarkAttendanceRequest.Mark;
import com.classos.management.classroom.ClassStatus;
import com.classos.management.schedule.ClassSessionStatus;
import com.classos.management.shared.BusinessCalendar;
import com.classos.management.shared.OrganizationScope;
import com.classos.management.shared.TenantAuditService;
import com.classos.management.shared.Texts;

/**
 * Điểm danh theo buổi (BR-004, AGENTS.md §5.3). Quy tắc:
 * <ul>
 * <li>Danh sách = ghi danh còn hiệu lực trong ngày học; mỗi (buổi, ghi danh) tối đa một bản ghi (DB giữ bằng unique + khóa ngoại ghép cùng lớp).</li>
 * <li>Chỉ điểm danh buổi SCHEDULED, từ ngày học trở đi (không điểm danh trước), lớp chưa lưu trữ; buổi hủy không điểm danh.</li>
 * <li>Chốt buổi chỉ khi mọi học viên trong danh sách đã có bản ghi (chưa điểm danh KHÔNG bị coi là vắng nên không được chốt bỏ sót, tránh sai học phí).</li>
 * <li>Sau khi chốt chỉ điều chỉnh được qua {@code adjust}: quyền riêng, bắt buộc lý do, mỗi thay đổi ghi audit cùng transaction.</li>
 * </ul>
 * Điểm danh, chốt và điều chỉnh của cùng một buổi khóa dòng buổi học nên xếp hàng với nhau.
 */
@Service
@Profile("!migrate-platform")
@ConditionalOnProperty(prefix = "classos.tenancy", name = "enabled", havingValue = "true", matchIfMissing = true)
public class AttendanceService {

	private static final String CHECK_IN_PREFIX = "classos:checkin:";

	private final AttendanceMapper mapper;
	private final AttendanceConverter converter;
	private final BusinessCalendar calendar;
	private final TenantAuditService audit;

	AttendanceService(AttendanceMapper mapper, AttendanceConverter converter, BusinessCalendar calendar, TenantAuditService audit) {
		this.mapper = mapper;
		this.converter = converter;
		this.calendar = calendar;
		this.audit = audit;
	}

	@Transactional(transactionManager = "tenantTransactionManager", readOnly = true)
	public AttendanceSheetResponse sheet(AccessContext access, UUID classId, UUID sessionId) {
		SessionLock session = mapper.findSession(classId, sessionId, visibleTo(access)).orElseThrow(AttendanceService::sessionNotFound);
		return toSheet(classId, sessionId, session, roster(classId, sessionId, session));
	}

	@Transactional(transactionManager = "tenantTransactionManager")
	public AttendanceSheetResponse mark(AccessContext access, UUID classId, UUID sessionId, MarkAttendanceRequest request) {
		SessionLock session = lock(access, classId, sessionId);
		requireOpenForMarking(session);
		List<AttendanceItem> roster = roster(classId, sessionId, session);
		requireInRoster(request.marks(), roster);
		for (Mark mark : request.marks()) {
			mapper.upsert(classId, sessionId, mark.enrollmentId(), mark.status(), Texts.blankToNull(mark.note()), access.userId());
		}
		return toSheet(classId, sessionId, session, roster(classId, sessionId, session));
	}

	/**
	 * Điểm danh bằng cách quét thẻ QR: một học viên mỗi lần, cùng quy tắc với điểm danh thường (lớp được phân công, buổi chưa chốt/hủy, đã đến ngày học,
	 * học viên thuộc danh sách của buổi). Quét lại không ghi đè điểm danh đã có (tránh quét nhầm biến "vắng có phép" thành "có mặt").
	 */
	@Transactional(transactionManager = "tenantTransactionManager")
	public CheckInResponse checkIn(AccessContext access, UUID classId, UUID sessionId, CheckInRequest request) {
		AttendanceStatus status = request.status() == null ? AttendanceStatus.PRESENT : request.status();
		if (status != AttendanceStatus.PRESENT && status != AttendanceStatus.LATE) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "Quét thẻ chỉ ghi nhận có mặt (PRESENT) hoặc đi muộn (LATE).");
		}
		SessionLock session = lock(access, classId, sessionId);
		requireOpenForMarking(session);
		String code = request.code().strip();
		if (code.startsWith(CHECK_IN_PREFIX)) {
			code = code.substring(CHECK_IN_PREFIX.length());
		}
		UUID studentId = mapper.findStudentByCheckInCode(code)
				.orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "Mã thẻ không đúng hoặc đã bị đổi."));
		List<AttendanceItem> roster = roster(classId, sessionId, session);
		AttendanceItem item = roster.stream().filter(candidate -> candidate.getStudentId().equals(studentId)).findFirst()
				.orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_CONFLICT, "Học viên không thuộc danh sách điểm danh của buổi này (chưa ghi danh vào lớp hoặc không còn hiệu lực trong ngày học)."));
		int marked = (int) roster.stream().filter(candidate -> candidate.getStatus() != null).count();
		if (item.getStatus() != null) {
			return new CheckInResponse(studentId, item.getStudentName(), item.getEnrollmentId(), item.getStatus(), true, marked, roster.size());
		}
		mapper.upsert(classId, sessionId, item.getEnrollmentId(), status, null, access.userId());
		return new CheckInResponse(studentId, item.getStudentName(), item.getEnrollmentId(), status, false, marked + 1, roster.size());
	}

	@Transactional(transactionManager = "tenantTransactionManager")
	public AttendanceSheetResponse complete(AccessContext access, UUID classId, UUID sessionId) {
		SessionLock session = lock(access, classId, sessionId);
		requireOpenForMarking(session);
		List<AttendanceItem> roster = roster(classId, sessionId, session);
		long unmarked = roster.stream().filter(item -> item.getStatus() == null).count();
		if (unmarked > 0) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Còn " + unmarked + " học viên chưa điểm danh; điểm danh đủ rồi mới chốt buổi.");
		}
		if (mapper.complete(classId, sessionId, access.userId()) == 0) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Buổi học vừa được người khác thay đổi. Hãy tải lại rồi thử lại.");
		}
		audit.record(access.userId(), "attendance.session_completed", "class_session", sessionId, ClassSessionStatus.SCHEDULED.name(),
				ClassSessionStatus.COMPLETED.name(), null);
		SessionLock completed = new SessionLock();
		completed.setStatus(ClassSessionStatus.COMPLETED);
		completed.setStartsAt(session.getStartsAt());
		completed.setEndsAt(session.getEndsAt());
		completed.setClassStatus(session.getClassStatus());
		return toSheet(classId, sessionId, completed, roster(classId, sessionId, session));
	}

	@Transactional(transactionManager = "tenantTransactionManager")
	public AttendanceSheetResponse adjust(AccessContext access, UUID classId, UUID sessionId, AdjustAttendanceRequest request) {
		SessionLock session = lock(access, classId, sessionId);
		if (session.getStatus() != ClassSessionStatus.COMPLETED) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Chỉ điều chỉnh được buổi đã chốt; buổi " + session.getStatus() + " thì điểm danh bình thường.");
		}
		if (session.getClassStatus() == ClassStatus.ARCHIVED) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Lớp đã lưu trữ, không điều chỉnh điểm danh được.");
		}
		List<AttendanceItem> roster = roster(classId, sessionId, session);
		requireInRoster(request.marks(), roster);
		Map<UUID, AttendanceItem> current = roster.stream().collect(Collectors.toMap(AttendanceItem::getEnrollmentId, Function.identity()));
		String reason = request.reason().strip();
		int changed = 0;
		for (Mark mark : request.marks()) {
			AttendanceItem item = current.get(mark.enrollmentId());
			String note = Texts.blankToNull(mark.note());
			if (item.getStatus() == mark.status() && Objects.equals(item.getNote(), note)) {
				continue;
			}
			mapper.upsert(classId, sessionId, mark.enrollmentId(), mark.status(), note, access.userId());
			audit.record(access.userId(), "attendance.adjusted", "class_session", sessionId,
					mark.enrollmentId() + ":" + (item.getStatus() == null ? "UNMARKED" : item.getStatus().name()),
					mark.enrollmentId() + ":" + mark.status().name(), reason);
			changed++;
		}
		if (changed == 0) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "Không có thay đổi nào so với điểm danh hiện tại.");
		}
		return toSheet(classId, sessionId, session, roster(classId, sessionId, session));
	}

	private SessionLock lock(AccessContext access, UUID classId, UUID sessionId) {
		return mapper.lockSession(classId, sessionId, visibleTo(access)).orElseThrow(AttendanceService::sessionNotFound);
	}

	private void requireOpenForMarking(SessionLock session) {
		if (session.getStatus() == ClassSessionStatus.CANCELLED) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Buổi học đã hủy, không điểm danh được.");
		}
		if (session.getStatus() == ClassSessionStatus.COMPLETED) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Buổi học đã chốt; muốn sửa hãy dùng điều chỉnh (cần quyền và lý do).");
		}
		if (session.getClassStatus() == ClassStatus.ARCHIVED) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Lớp đã lưu trữ, không điểm danh được.");
		}
		if (dateOf(session).isAfter(calendar.today())) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Chưa đến ngày học, chưa điểm danh được.");
		}
	}

	private static void requireInRoster(List<Mark> marks, List<AttendanceItem> roster) {
		Set<UUID> allowed = roster.stream().map(AttendanceItem::getEnrollmentId).collect(Collectors.toSet());
		Set<UUID> seen = new HashSet<>();
		for (Mark mark : marks) {
			if (!seen.add(mark.enrollmentId())) {
				throw new ApiException(ErrorCode.VALIDATION_FAILED, "Một ghi danh xuất hiện nhiều lần trong yêu cầu.");
			}
			if (!allowed.contains(mark.enrollmentId())) {
				throw new ApiException(ErrorCode.VALIDATION_FAILED, "Có ghi danh không thuộc danh sách điểm danh của buổi này (khác lớp hoặc không còn hiệu lực trong ngày học).");
			}
		}
	}

	private List<AttendanceItem> roster(UUID classId, UUID sessionId, SessionLock session) {
		return mapper.roster(classId, sessionId, dateOf(session));
	}

	private static LocalDate dateOf(SessionLock session) {
		return session.getStartsAt().atZoneSameInstant(BusinessCalendar.DEFAULT_ZONE).toLocalDate();
	}

	private AttendanceSheetResponse toSheet(UUID classId, UUID sessionId, SessionLock session, List<AttendanceItem> roster) {
		List<AttendanceItemResponse> items = roster.stream().map(converter::toResponse).toList();
		return new AttendanceSheetResponse(classId, sessionId, session.getStatus(), dateOf(session),
				session.getStartsAt().atZoneSameInstant(BusinessCalendar.DEFAULT_ZONE).toLocalTime(),
				session.getEndsAt().atZoneSameInstant(BusinessCalendar.DEFAULT_ZONE).toLocalTime(), items.size(),
				(int) items.stream().filter(item -> item.status() != null).count(), items);
	}

	/** Lớp ngoài phạm vi người gọi cho cùng phản hồi 404 như lớp/buổi không tồn tại. */
	private static UUID visibleTo(AccessContext access) {
		OrganizationScope.Visibility visibility = OrganizationScope.visibility(access);
		if (visibility.none()) {
			throw sessionNotFound();
		}
		return visibility.assignedUserId();
	}

	private static ApiException sessionNotFound() {
		return new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy buổi học.");
	}

}
