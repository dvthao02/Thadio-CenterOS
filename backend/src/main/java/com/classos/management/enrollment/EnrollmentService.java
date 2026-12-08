package com.classos.management.enrollment;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.classos.common.error.ApiException;
import com.classos.common.error.ErrorCode;
import com.classos.identity.access.AccessContext;
import com.classos.management.classroom.ClassStatus;
import com.classos.management.shared.BusinessCalendar;
import com.classos.management.shared.OrganizationScope;

/**
 * Ghi danh theo hiệu lực (BR-003): không trùng ghi danh ACTIVE cùng học viên và lớp (DB giữ bằng unique index một phần nên đồng thời
 * cũng an toàn); ghi danh chỉ vào lớp DRAFT/ACTIVE và học viên ACTIVE; kết thúc ghi danh giữ lịch sử, sau đó được ghi danh lại.
 */
@Service
@Profile("!migrate-platform")
@ConditionalOnProperty(prefix = "classos.tenancy", name = "enabled", havingValue = "true", matchIfMissing = true)
public class EnrollmentService {

	private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd/MM/yyyy");

	private final EnrollmentMapper mapper;
	private final EnrollmentConverter converter;
	private final BusinessCalendar calendar;

	EnrollmentService(EnrollmentMapper mapper, EnrollmentConverter converter, BusinessCalendar calendar) {
		this.mapper = mapper;
		this.converter = converter;
		this.calendar = calendar;
	}

	@Transactional(transactionManager = "tenantTransactionManager", readOnly = true)
	public List<EnrollmentResponse> listByClass(AccessContext access, UUID classId, EnrollmentStatus status) {
		requireClass(access, classId);
		return mapper.listByClass(classId, status).stream().map(converter::toResponse).toList();
	}

	@Transactional(transactionManager = "tenantTransactionManager", readOnly = true)
	public List<EnrollmentResponse> listByStudent(AccessContext access, UUID studentId, EnrollmentStatus status) {
		OrganizationScope.Visibility visibility = OrganizationScope.visibility(access);
		if (visibility.none() || mapper.findStudentStatus(studentId, visibility.assignedUserId()).isEmpty()) {
			throw new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy học viên.");
		}
		return mapper.listByStudent(studentId, status, visibility.assignedUserId()).stream().map(converter::toResponse).toList();
	}

	@Transactional(transactionManager = "tenantTransactionManager")
	public EnrollmentResponse enroll(AccessContext access, UUID classId, CreateEnrollmentRequest request) {
		ClassStatus classStatus = ClassStatus.valueOf(requireClass(access, classId));
		String studentStatus = mapper.findStudentStatus(request.studentId(), OrganizationScope.visibility(access).assignedUserId())
				.orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy học viên."));
		if (!classStatus.acceptsEnrollment()) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Lớp ở trạng thái " + classStatus + " không nhận ghi danh mới.");
		}
		if (!"ACTIVE".equals(studentStatus)) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Học viên đã lưu trữ, không ghi danh được.");
		}
		LocalDate from = request.effectiveFrom() != null ? request.effectiveFrom() : calendar.today();
		if (mapper.hasActive(request.studentId(), classId)) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Học viên đang được ghi danh vào lớp này.");
		}
		mapper.latestEndOnOrAfter(request.studentId(), classId, from).ifPresent(end -> {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Học viên đã ghi danh lớp này đến " + DAY.format(end)
					+ "; ngày ghi danh lại phải từ " + DAY.format(end.plusDays(1)) + " trở đi để không tính học phí hai lần.");
		});
		UUID id = mapper.insert(request.studentId(), classId, from);
		return converter.toResponse(mapper.findById(classId, id).orElseThrow());
	}

	@Transactional(transactionManager = "tenantTransactionManager")
	public EnrollmentResponse end(AccessContext access, UUID classId, UUID enrollmentId, LocalDate effectiveTo) {
		requireClass(access, classId);
		Enrollment current = mapper.findById(classId, enrollmentId)
				.orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy ghi danh."));
		LocalDate to = effectiveTo != null ? effectiveTo : calendar.today();
		if (current.getStatus() != EnrollmentStatus.ACTIVE) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Ghi danh đã kết thúc.");
		}
		if (to.isBefore(current.getEffectiveFrom())) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "Ngày kết thúc không được trước ngày bắt đầu hiệu lực (" + current.getEffectiveFrom() + ").");
		}
		if (mapper.end(classId, enrollmentId, to) == 0) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Ghi danh vừa được người khác thay đổi. Hãy tải lại rồi thử lại.");
		}
		return converter.toResponse(mapper.findById(classId, enrollmentId).orElseThrow());
	}

	private String requireClass(AccessContext access, UUID classId) {
		OrganizationScope.Visibility visibility = OrganizationScope.visibility(access);
		if (visibility.none()) {
			throw classNotFound();
		}
		return mapper.findClassStatus(classId, visibility.assignedUserId()).orElseThrow(EnrollmentService::classNotFound);
	}

	private static ApiException classNotFound() {
		return new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy lớp.");
	}

}
