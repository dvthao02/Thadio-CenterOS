package com.classos.management.fee;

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
import com.classos.management.shared.TenantAuditService;
import com.classos.management.shared.Texts;

/**
 * Chính sách học phí của tổ chức (BR-005, BR-007). Loại và mức giá bất biến (DB có trigger); đổi giá = tạo chính sách mới. Mọi thay đổi ghi audit
 * cùng transaction. Chỉ role phạm vi toàn tổ chức (kế toán, quản lý, chủ) xem được; giáo viên không có quyền tài chính.
 */
@Service
@Profile("!migrate-platform")
@ConditionalOnProperty(prefix = "classos.tenancy", name = "enabled", havingValue = "true", matchIfMissing = true)
public class FeePolicyService {

	private final FeePolicyMapper mapper;
	private final FeePolicyConverter converter;
	private final TenantAuditService audit;

	FeePolicyService(FeePolicyMapper mapper, FeePolicyConverter converter, TenantAuditService audit) {
		this.mapper = mapper;
		this.converter = converter;
		this.audit = audit;
	}

	@Transactional(transactionManager = "tenantTransactionManager", readOnly = true)
	public PageResponse<FeePolicyResponse> list(AccessContext access, RecordStatus status, FeePolicyType type, String query, int page, int size) {
		Paging.validate(page, size);
		String pattern = SearchText.toLikePattern(query);
		if (!OrganizationScope.covers(access)) {
			return new PageResponse<>(List.of(), page, size, 0);
		}
		List<FeePolicyResponse> items = mapper.list(status, type, pattern, size, Paging.offset(page, size)).stream().map(converter::toResponse).toList();
		return new PageResponse<>(items, page, size, mapper.count(status, type, pattern));
	}

	@Transactional(transactionManager = "tenantTransactionManager", readOnly = true)
	public FeePolicyResponse get(AccessContext access, UUID id) {
		return converter.toResponse(find(access, id));
	}

	@Transactional(transactionManager = "tenantTransactionManager")
	public FeePolicyResponse create(AccessContext access, CreateFeePolicyRequest request) {
		requireScope(access);
		Integer sessionsCount = request.sessionsCount();
		if (request.type() == FeePolicyType.PACKAGE ? sessionsCount == null || sessionsCount < 1 || sessionsCount > 500 : sessionsCount != null) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "Gói học phí cần số buổi từ 1 đến 500 (sessionsCount); các loại khác không có số buổi.");
		}
		FeePolicy created = mapper.insert(request.name().strip(), request.type(), FeeAmount.parse(request.amount()), Texts.blankToNull(request.note()), sessionsCount);
		audit.record(access.userId(), "fee.policy_created", "fee_policy", created.getId(), null,
				created.getType() + (sessionsCount == null ? "" : "x" + sessionsCount) + ":" + FeeAmount.format(created.getAmount()) + " " + created.getCurrency(), null);
		return converter.toResponse(created);
	}

	@Transactional(transactionManager = "tenantTransactionManager")
	public FeePolicyResponse update(AccessContext access, UUID id, UpdateFeePolicyRequest request) {
		FeePolicy current = find(access, id);
		if (current.getStatus() == RecordStatus.ARCHIVED) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Chính sách đã lưu trữ; hãy khôi phục trước khi sửa.");
		}
		if (mapper.update(id, request.name().strip(), Texts.blankToNull(request.note()), request.version()) == 0) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Chính sách đã được người khác thay đổi. Hãy tải lại rồi thử lại.");
		}
		return converter.toResponse(find(access, id));
	}

	@Transactional(transactionManager = "tenantTransactionManager")
	public FeePolicyResponse archive(AccessContext access, UUID id) {
		return changeStatus(access, id, RecordStatus.ACTIVE, RecordStatus.ARCHIVED, "fee.policy_archived");
	}

	@Transactional(transactionManager = "tenantTransactionManager")
	public FeePolicyResponse restore(AccessContext access, UUID id) {
		return changeStatus(access, id, RecordStatus.ARCHIVED, RecordStatus.ACTIVE, "fee.policy_restored");
	}

	private FeePolicyResponse changeStatus(AccessContext access, UUID id, RecordStatus expected, RecordStatus target, String auditAction) {
		FeePolicy current = find(access, id);
		if (mapper.updateStatusIfCurrent(id, expected, target) == 0) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Không thể chuyển chính sách từ " + current.getStatus() + " sang " + target + ".");
		}
		audit.record(access.userId(), auditAction, "fee_policy", id, expected.name(), target.name(), null);
		return converter.toResponse(find(access, id));
	}

	private FeePolicy find(AccessContext access, UUID id) {
		requireScope(access);
		return mapper.findById(id).orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy chính sách học phí."));
	}

	private static void requireScope(AccessContext access) {
		if (!OrganizationScope.covers(access)) {
			throw new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy chính sách học phí.");
		}
	}

}
