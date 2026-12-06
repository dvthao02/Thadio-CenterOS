package com.classos.management.teacher;

import java.util.List;
import java.util.UUID;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.classos.common.error.ApiException;
import com.classos.common.error.ErrorCode;
import com.classos.common.web.PageResponse;

/** Hồ sơ giáo viên của tổ chức hiện tại. Mọi phương thức chạy trong transaction tenant (search_path do TenantTransactionManager đặt). */
@Service
@Profile("!migrate-platform")
@ConditionalOnProperty(prefix = "classos.tenancy", name = "enabled", havingValue = "true", matchIfMissing = true)
public class TeacherService {

	private static final int MAX_PAGE_SIZE = 100;

	private final TeacherMapper mapper;
	private final TeacherConverter converter;

	TeacherService(TeacherMapper mapper, TeacherConverter converter) {
		this.mapper = mapper;
		this.converter = converter;
	}

	@Transactional(transactionManager = "tenantTransactionManager", readOnly = true)
	public PageResponse<TeacherResponse> list(TeacherStatus status, int page, int size) {
		if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED,
					"Tham số phân trang không hợp lệ: page >= 0 và 1 <= size <= " + MAX_PAGE_SIZE + ".");
		}
		List<TeacherResponse> items = mapper.list(status, size, (long) page * size).stream().map(converter::toResponse).toList();
		return new PageResponse<>(items, page, size, mapper.count(status));
	}

	@Transactional(transactionManager = "tenantTransactionManager", readOnly = true)
	public TeacherResponse get(UUID id) {
		return converter.toResponse(find(id));
	}

	@Transactional(transactionManager = "tenantTransactionManager")
	public TeacherResponse create(CreateTeacherRequest request) {
		return converter.toResponse(mapper.insert(request.fullName().strip(), blankToNull(request.phone()), blankToNull(request.email())));
	}

	@Transactional(transactionManager = "tenantTransactionManager")
	public TeacherResponse update(UUID id, UpdateTeacherRequest request) {
		Teacher current = find(id);
		if (current.getStatus() == TeacherStatus.ARCHIVED) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Hồ sơ đã lưu trữ; hãy khôi phục trước khi sửa.");
		}
		if (mapper.update(id, request.fullName().strip(), blankToNull(request.phone()), blankToNull(request.email()), request.version()) == 0) {
			throw staleVersion();
		}
		return converter.toResponse(find(id));
	}

	@Transactional(transactionManager = "tenantTransactionManager")
	public TeacherResponse archive(UUID id) {
		return changeStatus(id, TeacherStatus.ACTIVE, TeacherStatus.ARCHIVED);
	}

	@Transactional(transactionManager = "tenantTransactionManager")
	public TeacherResponse restore(UUID id) {
		return changeStatus(id, TeacherStatus.ARCHIVED, TeacherStatus.ACTIVE);
	}

	private TeacherResponse changeStatus(UUID id, TeacherStatus expected, TeacherStatus target) {
		Teacher current = find(id);
		if (mapper.updateStatusIfCurrent(id, expected, target) == 0) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT,
					"Không thể chuyển hồ sơ từ " + current.getStatus() + " sang " + target + ".");
		}
		return converter.toResponse(find(id));
	}

	private Teacher find(UUID id) {
		return mapper.findById(id).orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy giáo viên."));
	}

	private static ApiException staleVersion() {
		return new ApiException(ErrorCode.RESOURCE_CONFLICT, "Hồ sơ đã được người khác thay đổi. Hãy tải lại rồi thử lại.");
	}

	private static String blankToNull(String value) {
		return value == null || value.isBlank() ? null : value.strip();
	}

}
