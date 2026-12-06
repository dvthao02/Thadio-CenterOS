package com.classos.management.guardian;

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
import com.classos.management.shared.OrganizationScope;
import com.classos.management.shared.Paging;
import com.classos.management.shared.RecordStatus;
import com.classos.management.shared.SearchText;
import com.classos.management.shared.Texts;

/** Người giám hộ của tổ chức hiện tại. Dữ liệu liên hệ người lớn: chỉ người có phạm vi toàn tổ chức và quyền {@code guardian.manage}. */
@Service
@Profile("!migrate-platform")
@ConditionalOnProperty(prefix = "classos.tenancy", name = "enabled", havingValue = "true", matchIfMissing = true)
public class GuardianService {

	private final GuardianMapper mapper;
	private final GuardianConverter converter;

	GuardianService(GuardianMapper mapper, GuardianConverter converter) {
		this.mapper = mapper;
		this.converter = converter;
	}

	@Transactional(transactionManager = "tenantTransactionManager", readOnly = true)
	public PageResponse<GuardianResponse> list(AccessContext access, RecordStatus status, String query, int page, int size) {
		Paging.validate(page, size);
		String pattern = SearchText.toLikePattern(query);
		if (!OrganizationScope.covers(access)) {
			return new PageResponse<>(List.of(), page, size, 0);
		}
		List<GuardianResponse> items = mapper.list(status, pattern, size, Paging.offset(page, size)).stream().map(converter::toResponse).toList();
		return new PageResponse<>(items, page, size, mapper.count(status, pattern));
	}

	@Transactional(transactionManager = "tenantTransactionManager", readOnly = true)
	public GuardianResponse get(AccessContext access, UUID id) {
		return converter.toResponse(find(access, id));
	}

	@Transactional(transactionManager = "tenantTransactionManager")
	public GuardianResponse create(CreateGuardianRequest request) {
		return converter.toResponse(mapper.insert(request.fullName().strip(), Texts.blankToNull(request.phone()), Texts.blankToNull(request.email())));
	}

	@Transactional(transactionManager = "tenantTransactionManager")
	public GuardianResponse update(AccessContext access, UUID id, UpdateGuardianRequest request) {
		Guardian current = find(access, id);
		if (current.getStatus() == RecordStatus.ARCHIVED) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Hồ sơ đã lưu trữ; hãy khôi phục trước khi sửa.");
		}
		if (mapper.update(id, request.fullName().strip(), Texts.blankToNull(request.phone()), Texts.blankToNull(request.email()), request.version()) == 0) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Hồ sơ đã được người khác thay đổi. Hãy tải lại rồi thử lại.");
		}
		return converter.toResponse(find(access, id));
	}

	@Transactional(transactionManager = "tenantTransactionManager")
	public GuardianResponse archive(AccessContext access, UUID id) {
		return changeStatus(access, id, RecordStatus.ACTIVE, RecordStatus.ARCHIVED);
	}

	@Transactional(transactionManager = "tenantTransactionManager")
	public GuardianResponse restore(AccessContext access, UUID id) {
		return changeStatus(access, id, RecordStatus.ARCHIVED, RecordStatus.ACTIVE);
	}

	private GuardianResponse changeStatus(AccessContext access, UUID id, RecordStatus expected, RecordStatus target) {
		Guardian current = find(access, id);
		if (mapper.updateStatusIfCurrent(id, expected, target) == 0) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Không thể chuyển hồ sơ từ " + current.getStatus() + " sang " + target + ".");
		}
		return converter.toResponse(find(access, id));
	}

	private Guardian find(AccessContext access, UUID id) {
		if (!OrganizationScope.covers(access)) {
			throw notFound();
		}
		return mapper.findById(id).orElseThrow(GuardianService::notFound);
	}

	private static ApiException notFound() {
		return new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy người giám hộ.");
	}

}
