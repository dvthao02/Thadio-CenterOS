package com.classos.management.student;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.classos.common.error.ApiException;
import com.classos.common.error.ErrorCode;
import com.classos.common.web.PageResponse;
import com.classos.identity.access.AccessContext;
import com.classos.management.enrollment.EnrollmentClosing;
import com.classos.management.shared.OrganizationScope;
import com.classos.management.shared.Paging;
import com.classos.management.shared.RecordStatus;
import com.classos.management.shared.SearchText;
import com.classos.management.shared.TenantAuditService;
import com.classos.tenancy.TenantPlan;
import com.classos.management.shared.Texts;

/** Hồ sơ học viên của tổ chức hiện tại. Người không có phạm vi toàn tổ chức thấy rỗng/404 cho tới khi có lọc theo lớp (TASK-016). */
@Service
@Profile("!migrate-platform")
@ConditionalOnProperty(prefix = "classos.tenancy", name = "enabled", havingValue = "true", matchIfMissing = true)
public class StudentService {

	private final StudentMapper mapper;
	private final StudentConverter converter;
	private final TenantAuditService audit;
	private final TenantPlan plan;
	private final EnrollmentClosing enrollments;

	StudentService(StudentMapper mapper, StudentConverter converter, TenantAuditService audit, TenantPlan plan, EnrollmentClosing enrollments) {
		this.mapper = mapper;
		this.converter = converter;
		this.audit = audit;
		this.plan = plan;
		this.enrollments = enrollments;
	}

	@Transactional(transactionManager = "tenantTransactionManager", readOnly = true)
	public PageResponse<StudentResponse> list(AccessContext access, RecordStatus status, String query, int page, int size) {
		Paging.validate(page, size);
		String pattern = SearchText.toLikePattern(query);
		OrganizationScope.Visibility visibility = OrganizationScope.visibility(access);
		if (visibility.none()) {
			return new PageResponse<>(List.of(), page, size, 0);
		}
		List<StudentResponse> items = mapper.list(status, pattern, visibility.assignedUserId(), size, Paging.offset(page, size)).stream()
				.map(converter::toResponse).toList();
		return new PageResponse<>(items, page, size, mapper.count(status, pattern, visibility.assignedUserId()));
	}

	@Transactional(transactionManager = "tenantTransactionManager", readOnly = true)
	public StudentResponse get(AccessContext access, UUID id) {
		return converter.toResponse(find(access, id));
	}

	@Transactional(transactionManager = "tenantTransactionManager")
	public StudentResponse create(AccessContext access, CreateStudentRequest request) {
		requireCapacity(access, 1);
		return createWithoutCapacityCheck(request);
	}

	/**
	 * Cho luồng nhập hàng loạt đã kiểm {@link #requireCapacity} một lần cho cả lô. Hạn mức là hạn mức MỀM theo gói dịch vụ (hai yêu cầu đồng thời sát ngưỡng có thể
	 * vượt vài học viên), không phải ranh giới bảo mật.
	 */
	public StudentResponse createWithoutCapacityCheck(CreateStudentRequest request) {
		return converter.toResponse(mapper.insert(request.fullName().strip(), request.birthDate(),
				Texts.blankToNull(request.phone()), Texts.blankToNull(request.email()), Texts.blankToNull(request.note())));
	}

	@Transactional(transactionManager = "tenantTransactionManager", readOnly = true)
	public CheckInCodeResponse checkInCode(AccessContext access, UUID id) {
		Student student = find(access, id);
		return CheckInCodeResponse.of(id, student.getFullName(), mapper.findCheckInCode(id).orElseThrow());
	}

	/** Đổi mã khi thẻ bị mất/lộ: mã cũ vô hiệu ngay. Ghi audit (không ghi mã). */
	@Transactional(transactionManager = "tenantTransactionManager")
	public CheckInCodeResponse rotateCheckInCode(AccessContext access, UUID id) {
		Student student = find(access, id);
		String code = mapper.rotateCheckInCode(id).orElseThrow();
		audit.record(access.userId(), "student.check_in_code_rotated", "student", id, null, null, null);
		return CheckInCodeResponse.of(id, student.getFullName(), code);
	}

	@Transactional(transactionManager = "tenantTransactionManager")
	public StudentResponse update(AccessContext access, UUID id, UpdateStudentRequest request) {
		Student current = find(access, id);
		if (current.getStatus() == RecordStatus.ARCHIVED) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Hồ sơ đã lưu trữ; hãy khôi phục trước khi sửa.");
		}
		if (mapper.update(id, request.fullName().strip(), request.birthDate(), Texts.blankToNull(request.phone()),
				Texts.blankToNull(request.email()), Texts.blankToNull(request.note()), request.version()) == 0) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Hồ sơ đã được người khác thay đổi. Hãy tải lại rồi thử lại.");
		}
		return converter.toResponse(find(access, id));
	}

	@Transactional(transactionManager = "tenantTransactionManager")
	public StudentResponse archive(AccessContext access, UUID id, LocalDate lastDay) {
		StudentResponse archived = changeStatus(access, id, RecordStatus.ACTIVE, RecordStatus.ARCHIVED);
		enrollments.closeForStudent(access.userId(), id, lastDay);
		return archived;
	}

	@Transactional(transactionManager = "tenantTransactionManager")
	public StudentResponse restore(AccessContext access, UUID id) {
		requireCapacity(access, 1);
		return changeStatus(access, id, RecordStatus.ARCHIVED, RecordStatus.ACTIVE);
	}

	private StudentResponse changeStatus(AccessContext access, UUID id, RecordStatus expected, RecordStatus target) {
		Student current = find(access, id);
		if (mapper.updateStatusIfCurrent(id, expected, target) == 0) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Không thể chuyển hồ sơ từ " + current.getStatus() + " sang " + target + ".");
		}
		return converter.toResponse(find(access, id));
	}

	/** Từ chối khi thêm {@code adding} học viên đang hoạt động sẽ vượt hạn mức của gói dịch vụ hiện hành của tổ chức (409 PLAN_LIMIT_REACHED). */
	public void requireCapacity(AccessContext access, int adding) {
		Integer limit = plan.current(access.tenantId()).studentLimit();
		if (limit == null) {
			return;
		}
		long active = mapper.count(RecordStatus.ACTIVE, null, null);
		if (active + adding > limit) {
			throw new ApiException(ErrorCode.PLAN_LIMIT_REACHED, "Gói dịch vụ hiện tại cho tối đa " + limit + " học viên đang hoạt động (đang có " + active
					+ "). Hãy lưu trữ bớt học viên hoặc liên hệ để nâng cấp gói.");
		}
	}

	/** Học viên ngoài phạm vi của người gọi cho cùng phản hồi 404 như học viên không tồn tại (không dò được ID). */
	private Student find(AccessContext access, UUID id) {
		OrganizationScope.Visibility visibility = OrganizationScope.visibility(access);
		if (visibility.none()) {
			throw notFound();
		}
		return mapper.findById(id, visibility.assignedUserId()).orElseThrow(StudentService::notFound);
	}

	private static ApiException notFound() {
		return new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy học viên.");
	}

}
