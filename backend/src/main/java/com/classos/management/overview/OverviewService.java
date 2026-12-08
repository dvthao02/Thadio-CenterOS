package com.classos.management.overview;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.classos.common.error.ApiException;
import com.classos.common.error.ErrorCode;
import com.classos.common.web.PageResponse;
import com.classos.identity.access.AccessContext;
import com.classos.identity.access.Permission;
import com.classos.management.fee.FeeAmount;
import com.classos.management.overview.OverviewResponses.ClassCard;
import com.classos.management.overview.OverviewResponses.ClassRef;
import com.classos.management.overview.OverviewResponses.GuardianContact;
import com.classos.management.overview.OverviewResponses.SessionSlot;
import com.classos.management.overview.OverviewResponses.StudentCard;
import com.classos.management.shared.BusinessCalendar;
import com.classos.management.shared.OrganizationScope;
import com.classos.management.shared.Paging;
import com.classos.management.shared.SearchText;

/** Danh sách lớp và học viên kèm những gì cần nhìn thấy ngay, theo đúng quyền và phạm vi của người gọi. */
@Service
@Profile("!migrate-platform")
@ConditionalOnProperty(prefix = "classos.tenancy", name = "enabled", havingValue = "true", matchIfMissing = true)
public class OverviewService {

	private final OverviewMapper mapper;
	private final BusinessCalendar calendar;

	OverviewService(OverviewMapper mapper, BusinessCalendar calendar) {
		this.mapper = mapper;
		this.calendar = calendar;
	}

	@Transactional(transactionManager = "tenantTransactionManager", readOnly = true)
	public PageResponse<ClassCard> classes(AccessContext access, String status, String query, int page, int size) {
		Paging.validate(page, size);
		String pattern = SearchText.toLikePattern(query);
		OrganizationScope.Visibility visibility = OrganizationScope.visibility(access);
		if (visibility.none()) {
			return new PageResponse<>(List.of(), page, size, 0);
		}
		OffsetDateTime todayStart = calendar.today().atStartOfDay(BusinessCalendar.DEFAULT_ZONE).toOffsetDateTime();
		List<ClassOverviewRow> rows = mapper.classes(status, pattern, visibility.assignedUserId(), todayStart, size, Paging.offset(page, size));
		boolean withTeachers = access.permissions().contains(Permission.TEACHER_READ);
		Map<UUID, List<NamedLink>> teachers = withTeachers && !rows.isEmpty()
				? byOwner(mapper.teachersOf(rows.stream().map(ClassOverviewRow::getId).toList()))
				: Map.of();
		List<ClassCard> items = rows.stream()
				.map(row -> new ClassCard(row.getId(), row.getName(), row.getSubject(), row.getStatus(), row.getStudentCount(),
						withTeachers ? teachers.getOrDefault(row.getId(), List.of()).stream().map(NamedLink::getName).toList() : null,
						slot(row.getNextSessionId(), row.getNextStartsAt(), row.getNextEndsAt()), row.getPendingSessionCount(),
						slot(row.getPendingSessionId(), row.getPendingStartsAt(), row.getPendingEndsAt())))
				.toList();
		return new PageResponse<>(items, page, size, mapper.countClasses(status, pattern, visibility.assignedUserId()));
	}

	@Transactional(transactionManager = "tenantTransactionManager", readOnly = true)
	public PageResponse<StudentCard> students(AccessContext access, String status, String query, UUID classId, boolean onlyDebtors,
			int page, int size) {
		Paging.validate(page, size);
		String pattern = SearchText.toLikePattern(query);
		boolean withDebt = access.permissions().contains(Permission.TUITION_READ);
		if (onlyDebtors && !withDebt) {
			throw new ApiException(ErrorCode.ACCESS_DENIED, "Tài khoản không có quyền xem công nợ.");
		}
		OrganizationScope.Visibility visibility = OrganizationScope.visibility(access);
		if (visibility.none()) {
			return new PageResponse<>(List.of(), page, size, 0);
		}
		StudentFilter filter = new StudentFilter(status, pattern, classId, onlyDebtors, visibility.assignedUserId(),
				access.permissions().contains(Permission.GUARDIAN_MANAGE), withDebt);
		List<StudentOverviewRow> rows = mapper.students(filter, size, Paging.offset(page, size));
		Map<UUID, List<NamedLink>> classes = rows.isEmpty() ? Map.of()
				: byOwner(mapper.classesOf(rows.stream().map(StudentOverviewRow::getId).toList(), visibility.assignedUserId()));
		List<StudentCard> items = rows.stream()
				.map(row -> new StudentCard(row.getId(), row.getFullName(), row.getBirthDate(), row.getPhone(), row.getStatus(),
						classes.getOrDefault(row.getId(), List.of()).stream().map(link -> new ClassRef(link.getId(), link.getName())).toList(),
						row.getGuardianName() == null ? null
								: new GuardianContact(row.getGuardianName(), row.getGuardianPhone(), row.getGuardianRelationship()),
						row.getOutstandingAmount() == null ? null : FeeAmount.format(row.getOutstandingAmount())))
				.toList();
		return new PageResponse<>(items, page, size, mapper.countStudents(filter));
	}

	private static Map<UUID, List<NamedLink>> byOwner(List<NamedLink> links) {
		return links.stream().collect(Collectors.groupingBy(NamedLink::getOwnerId));
	}

	private static SessionSlot slot(UUID id, OffsetDateTime startsAt, OffsetDateTime endsAt) {
		if (id == null) {
			return null;
		}
		var start = startsAt.atZoneSameInstant(BusinessCalendar.DEFAULT_ZONE);
		return new SessionSlot(id, start.toLocalDate(), start.toLocalTime(), endsAt.atZoneSameInstant(BusinessCalendar.DEFAULT_ZONE).toLocalTime());
	}

}
