package com.classos.management.schedule;

import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.classos.common.error.ApiException;
import com.classos.common.error.ErrorCode;
import com.classos.common.web.PageResponse;
import com.classos.identity.access.AccessContext;
import com.classos.management.classroom.ClassStatus;
import com.classos.management.shared.BusinessCalendar;
import com.classos.management.shared.OrganizationScope;
import com.classos.management.shared.Paging;
import com.classos.management.shared.Texts;

/**
 * Buổi học của lớp. Giờ nhận/trả theo múi giờ nghiệp vụ của tổ chức (Asia/Ho_Chi_Minh), lưu TIMESTAMPTZ. Mọi thay đổi của một lớp khóa dòng lớp
 * trước để hai yêu cầu đồng thời không tạo hai buổi chồng giờ; DB còn giữ unique (lớp, giờ bắt đầu) cho buổi chưa hủy.
 * Buổi COMPLETED do chốt điểm danh (TASK-018) đặt; ở đây chỉ tạo, sinh lặp tuần, đổi lịch và hủy buổi SCHEDULED.
 */
@Service
@Profile("!migrate-platform")
@ConditionalOnProperty(prefix = "classos.tenancy", name = "enabled", havingValue = "true", matchIfMissing = true)
public class ClassSessionService {

	static final int MAX_GENERATED_SESSIONS = 200;
	static final long MAX_GENERATE_DAYS = 366;
	static final long MAX_CALENDAR_DAYS = 93;
	private static final Duration MAX_DURATION = Duration.ofHours(12);

	private final ClassSessionMapper mapper;
	private final ClassSessionConverter converter;

	ClassSessionService(ClassSessionMapper mapper, ClassSessionConverter converter) {
		this.mapper = mapper;
		this.converter = converter;
	}

	/** Buổi của một lớp (lớp phải nằm trong phạm vi người gọi). */
	@Transactional(transactionManager = "tenantTransactionManager", readOnly = true)
	public PageResponse<ClassSessionResponse> listByClass(AccessContext access, UUID classId, ClassSessionStatus status, LocalDate from, LocalDate to,
			int page, int size) {
		Paging.validate(page, size);
		requireRange(from, to, false);
		OrganizationScope.Visibility visibility = visibility(access);
		mapper.findClassStatus(classId, visibility.assignedUserId()).orElseThrow(ClassSessionService::classNotFound);
		return page(classId, status, from, to, visibility, page, size);
	}

	/** Lịch của mọi lớp trong phạm vi người gọi; bắt buộc có khoảng ngày (tối đa 93 ngày) để truy vấn có giới hạn. */
	@Transactional(transactionManager = "tenantTransactionManager", readOnly = true)
	public PageResponse<ClassSessionResponse> calendar(AccessContext access, UUID classId, ClassSessionStatus status, LocalDate from, LocalDate to,
			int page, int size) {
		Paging.validate(page, size);
		if (from == null || to == null) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "Cần cả from và to (YYYY-MM-DD) để xem lịch.");
		}
		requireRange(from, to, true);
		OrganizationScope.Visibility visibility = visibility(access);
		if (classId != null) {
			mapper.findClassStatus(classId, visibility.assignedUserId()).orElseThrow(ClassSessionService::classNotFound);
		}
		return page(classId, status, from, to, visibility, page, size);
	}

	@Transactional(transactionManager = "tenantTransactionManager", readOnly = true)
	public ClassSessionResponse get(AccessContext access, UUID classId, UUID id) {
		mapper.findClassStatus(classId, visibility(access).assignedUserId()).orElseThrow(ClassSessionService::classNotFound);
		return converter.toResponse(find(classId, id));
	}

	@Transactional(transactionManager = "tenantTransactionManager")
	public ClassSessionResponse create(AccessContext access, UUID classId, CreateClassSessionRequest request) {
		requireOpenClass(access, classId, true);
		OffsetDateTime startsAt = at(request.date(), request.startTime());
		OffsetDateTime endsAt = at(request.date(), request.endTime());
		requirePeriod(request.startTime(), request.endTime(), startsAt, endsAt);
		if (mapper.overlapExists(classId, startsAt, endsAt, null)) {
			throw overlap();
		}
		UUID id = insert(classId, startsAt, endsAt, Texts.blankToNull(request.note()));
		return converter.toResponse(find(classId, id));
	}

	@Transactional(transactionManager = "tenantTransactionManager")
	public GenerateClassSessionsResponse generate(AccessContext access, UUID classId, GenerateClassSessionsRequest request) {
		if (request.fromDate().isAfter(request.toDate())) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "fromDate không được sau toDate.");
		}
		if (ChronoUnit.DAYS.between(request.fromDate(), request.toDate()) + 1 > MAX_GENERATE_DAYS) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "Khoảng sinh buổi tối đa " + MAX_GENERATE_DAYS + " ngày.");
		}
		Set<DayOfWeek> weekdays = request.weekdays();
		List<LocalDate> dates = request.fromDate().datesUntil(request.toDate().plusDays(1)).filter(date -> weekdays.contains(date.getDayOfWeek())).toList();
		if (dates.size() > MAX_GENERATED_SESSIONS) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "Một lần sinh tối đa " + MAX_GENERATED_SESSIONS + " buổi; hãy chia nhỏ khoảng ngày.");
		}
		requirePeriod(request.startTime(), request.endTime(), at(request.fromDate(), request.startTime()), at(request.fromDate(), request.endTime()));
		requireOpenClass(access, classId, true);
		int created = 0;
		int skipped = 0;
		for (LocalDate date : dates) {
			OffsetDateTime startsAt = at(date, request.startTime());
			OffsetDateTime endsAt = at(date, request.endTime());
			if (mapper.overlapExists(classId, startsAt, endsAt, null)) {
				skipped++;
			}
			else {
				mapper.insert(classId, startsAt, endsAt, null);
				created++;
			}
		}
		return new GenerateClassSessionsResponse(created, skipped);
	}

	@Transactional(transactionManager = "tenantTransactionManager")
	public ClassSessionResponse update(AccessContext access, UUID classId, UUID id, UpdateClassSessionRequest request) {
		requireOpenClass(access, classId, false);
		ClassSession current = find(classId, id);
		requireScheduled(current);
		OffsetDateTime startsAt = at(request.date(), request.startTime());
		OffsetDateTime endsAt = at(request.date(), request.endTime());
		requirePeriod(request.startTime(), request.endTime(), startsAt, endsAt);
		if (mapper.overlapExists(classId, startsAt, endsAt, id)) {
			throw overlap();
		}
		int updated;
		try {
			updated = mapper.update(classId, id, startsAt, endsAt, Texts.blankToNull(request.note()), request.version());
		}
		catch (DuplicateKeyException e) {
			throw overlap();
		}
		if (updated == 0) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Buổi học đã được người khác thay đổi. Hãy tải lại rồi thử lại.");
		}
		return converter.toResponse(find(classId, id));
	}

	@Transactional(transactionManager = "tenantTransactionManager")
	public ClassSessionResponse cancel(AccessContext access, UUID classId, UUID id, String reason) {
		requireOpenClass(access, classId, false);
		requireScheduled(find(classId, id));
		if (mapper.cancel(classId, id, Texts.blankToNull(reason)) == 0) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Buổi học vừa được người khác thay đổi. Hãy tải lại rồi thử lại.");
		}
		return converter.toResponse(find(classId, id));
	}

	private PageResponse<ClassSessionResponse> page(UUID classId, ClassSessionStatus status, LocalDate from, LocalDate to,
			OrganizationScope.Visibility visibility, int page, int size) {
		OffsetDateTime fromAt = from == null ? null : at(from, LocalTime.MIDNIGHT);
		OffsetDateTime toAt = to == null ? null : at(to.plusDays(1), LocalTime.MIDNIGHT);
		List<ClassSessionResponse> items = mapper.list(classId, status, fromAt, toAt, visibility.assignedUserId(), size, Paging.offset(page, size)).stream()
				.map(converter::toResponse).toList();
		return new PageResponse<>(items, page, size, mapper.count(classId, status, fromAt, toAt, visibility.assignedUserId()));
	}

	/** Khóa lớp trong phạm vi người gọi. Lớp lưu trữ không đổi lịch; tạo mới buổi chỉ vào lớp DRAFT/ACTIVE. */
	private void requireOpenClass(AccessContext access, UUID classId, boolean forNewSessions) {
		OrganizationScope.Visibility visibility = visibility(access);
		ClassStatus status = ClassStatus.valueOf(mapper.lockClassStatus(classId, visibility.assignedUserId()).orElseThrow(ClassSessionService::classNotFound));
		if (status == ClassStatus.ARCHIVED || (forNewSessions && !status.acceptsEnrollment())) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Lớp ở trạng thái " + status + " không đổi được lịch học.");
		}
	}

	private static OrganizationScope.Visibility visibility(AccessContext access) {
		OrganizationScope.Visibility visibility = OrganizationScope.visibility(access);
		if (visibility.none()) {
			throw classNotFound();
		}
		return visibility;
	}

	private UUID insert(UUID classId, OffsetDateTime startsAt, OffsetDateTime endsAt, String note) {
		try {
			return mapper.insert(classId, startsAt, endsAt, note);
		}
		catch (DuplicateKeyException e) {
			throw overlap();
		}
	}

	private ClassSession find(UUID classId, UUID id) {
		return mapper.findById(classId, id).orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy buổi học."));
	}

	private static void requireScheduled(ClassSession session) {
		if (session.getStatus() != ClassSessionStatus.SCHEDULED) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Buổi học ở trạng thái " + session.getStatus() + " không sửa/hủy được.");
		}
	}

	private static void requirePeriod(LocalTime startTime, LocalTime endTime, OffsetDateTime startsAt, OffsetDateTime endsAt) {
		if (!endTime.isAfter(startTime)) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "Giờ kết thúc phải sau giờ bắt đầu (trong cùng một ngày).");
		}
		if (Duration.between(startsAt, endsAt).compareTo(MAX_DURATION) > 0) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "Một buổi học dài tối đa 12 giờ.");
		}
	}

	private static void requireRange(LocalDate from, LocalDate to, boolean bounded) {
		if (from != null && to != null && from.isAfter(to)) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "from không được sau to.");
		}
		if (bounded && ChronoUnit.DAYS.between(from, to) + 1 > MAX_CALENDAR_DAYS) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "Khoảng xem lịch tối đa " + MAX_CALENDAR_DAYS + " ngày.");
		}
	}

	private static OffsetDateTime at(LocalDate date, LocalTime time) {
		return date.atTime(time).atZone(BusinessCalendar.DEFAULT_ZONE).toOffsetDateTime();
	}

	private static ApiException overlap() {
		return new ApiException(ErrorCode.RESOURCE_CONFLICT, "Lớp đã có buổi học trùng hoặc chồng giờ.");
	}

	private static ApiException classNotFound() {
		return new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy lớp.");
	}

}
