package com.classos.management.classroom;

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
import com.classos.management.shared.SearchText;
import com.classos.management.shared.Texts;

/** Lớp học của tổ chức hiện tại. Người không có phạm vi toàn tổ chức thấy rỗng/404 cho tới khi có lọc theo lớp được phân công. */
@Service
@Profile("!migrate-platform")
@ConditionalOnProperty(prefix = "classos.tenancy", name = "enabled", havingValue = "true", matchIfMissing = true)
public class ClassroomService {

	private final ClassroomMapper mapper;
	private final ClassroomConverter converter;
	private final EnrollmentClosing enrollments;

	ClassroomService(ClassroomMapper mapper, ClassroomConverter converter, EnrollmentClosing enrollments) {
		this.mapper = mapper;
		this.converter = converter;
		this.enrollments = enrollments;
	}

	@Transactional(transactionManager = "tenantTransactionManager", readOnly = true)
	public PageResponse<ClassroomResponse> list(AccessContext access, ClassStatus status, String query, int page, int size) {
		Paging.validate(page, size);
		String pattern = SearchText.toLikePattern(query);
		OrganizationScope.Visibility visibility = OrganizationScope.visibility(access);
		if (visibility.none()) {
			return new PageResponse<>(List.of(), page, size, 0);
		}
		List<ClassroomResponse> items = mapper.list(status, pattern, visibility.assignedUserId(), size, Paging.offset(page, size)).stream()
				.map(converter::toResponse).toList();
		return new PageResponse<>(items, page, size, mapper.count(status, pattern, visibility.assignedUserId()));
	}

	@Transactional(transactionManager = "tenantTransactionManager", readOnly = true)
	public ClassroomResponse get(AccessContext access, UUID id) {
		return converter.toResponse(find(access, id));
	}

	@Transactional(transactionManager = "tenantTransactionManager")
	public ClassroomResponse create(CreateClassroomRequest request) {
		requirePeriod(request.startsOn(), request.endsOn());
		UUID branchId = request.branchId();
		if (branchId == null) {
			branchId = mapper.findDefaultBranchId().orElseThrow(() -> new IllegalStateException("Tổ chức chưa có chi nhánh mặc định"));
		}
		else if (!mapper.isActiveBranch(branchId)) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "Chi nhánh không tồn tại hoặc không hoạt động.");
		}
		return converter.toResponse(mapper.insert(branchId, request.name().strip(), Texts.blankToNull(request.subject()),
				request.startsOn(), request.endsOn()));
	}

	@Transactional(transactionManager = "tenantTransactionManager")
	public ClassroomResponse update(AccessContext access, UUID id, UpdateClassroomRequest request) {
		requirePeriod(request.startsOn(), request.endsOn());
		Classroom current = find(access, id);
		if (current.getStatus() == ClassStatus.ARCHIVED) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Lớp đã lưu trữ, không sửa được.");
		}
		if (mapper.update(id, request.name().strip(), Texts.blankToNull(request.subject()), request.startsOn(), request.endsOn(),
				request.version()) == 0) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Lớp đã được người khác thay đổi. Hãy tải lại rồi thử lại.");
		}
		return converter.toResponse(find(access, id));
	}

	@Transactional(transactionManager = "tenantTransactionManager")
	public ClassroomResponse changeStatus(AccessContext access, UUID id, ClassStatus target, LocalDate lastDay) {
		Classroom current = find(access, id);
		if (!current.getStatus().canMoveTo(target)) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Không thể chuyển lớp từ " + current.getStatus() + " sang " + target + ".");
		}
		if (mapper.updateStatusIfCurrent(id, current.getStatus(), target) == 0) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Trạng thái lớp vừa được người khác thay đổi. Hãy tải lại rồi thử lại.");
		}
		if (!target.acceptsEnrollment()) {
			enrollments.closeForClass(access.userId(), id, lastDay);
		}
		return converter.toResponse(find(access, id));
	}

	private Classroom find(AccessContext access, UUID id) {
		OrganizationScope.Visibility visibility = OrganizationScope.visibility(access);
		if (visibility.none()) {
			throw notFound();
		}
		return mapper.findById(id, visibility.assignedUserId()).orElseThrow(ClassroomService::notFound);
	}

	private static void requirePeriod(LocalDate startsOn, LocalDate endsOn) {
		if (startsOn != null && endsOn != null && startsOn.isAfter(endsOn)) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "Ngày bắt đầu không được sau ngày kết thúc.");
		}
	}

	private static ApiException notFound() {
		return new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy lớp.");
	}

}
