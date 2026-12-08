package com.classos.platform.support;

import java.util.UUID;

import org.springframework.context.annotation.Profile;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.classos.audit.AuditAction;
import com.classos.audit.AuditService;
import com.classos.common.auth.AuthenticatedUser;
import com.classos.common.error.ApiException;
import com.classos.common.error.ErrorCode;
import com.classos.common.web.PageResponse;
import com.classos.tenancy.registry.TenantMapper;

/** Sổ hỗ trợ nội bộ. Nhật ký audit chỉ ghi trạng thái, không chép tiêu đề hay ghi chú. */
@Service
@Profile("!migrate-platform")
class SupportService {

	private static final int MAX_PAGE_SIZE = 100;

	private final SupportMapper mapper;
	private final TenantMapper tenants;
	private final AuditService audit;

	SupportService(SupportMapper mapper, TenantMapper tenants, AuditService audit) {
		this.mapper = mapper;
		this.tenants = tenants;
		this.audit = audit;
	}

	@Transactional(readOnly = true, transactionManager = "platformTransactionManager")
	PageResponse<SupportResponses.Item> list(SupportStatus status, UUID tenantId, int page, int size) {
		if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "Tham số phân trang không hợp lệ: page >= 0 và 1 <= size <= " + MAX_PAGE_SIZE + ".");
		}
		String wanted = status == null ? null : status.name();
		return new PageResponse<>(mapper.list(wanted, tenantId, size, (long) page * size).stream().map(SupportService::item).toList(), page, size,
				mapper.count(wanted, tenantId));
	}

	@Transactional(readOnly = true, transactionManager = "platformTransactionManager")
	SupportResponses.Detail detail(UUID id) {
		return new SupportResponses.Detail(item(require(id)), mapper.notes(id).stream()
				.map(note -> new SupportResponses.Note(note.id, note.body, note.createdByName, note.createdAt)).toList());
	}

	@Transactional(transactionManager = "platformTransactionManager")
	SupportResponses.Detail create(SupportRequests.Create request) {
		tenants.findById(request.tenantId()).orElseThrow(() -> new ApiException(ErrorCode.TENANT_NOT_FOUND, "Không tìm thấy tổ chức."));
		UUID id = mapper.insertCase(request.tenantId(), request.title().strip(), currentActor());
		if (request.note() != null && !request.note().isBlank()) {
			mapper.insertNote(id, request.note().strip(), currentActor());
		}
		audit.record(AuditAction.SUPPORT_CASE_CREATED, id, request.tenantId(), null, SupportStatus.OPEN.name(), null);
		return detail(id);
	}

	@Transactional(transactionManager = "platformTransactionManager")
	SupportResponses.Detail addNote(UUID id, SupportRequests.AddNote request) {
		require(id);
		mapper.insertNote(id, request.body().strip(), currentActor());
		mapper.touch(id);
		return detail(id);
	}

	@Transactional(transactionManager = "platformTransactionManager")
	SupportResponses.Detail changeStatus(UUID id, SupportRequests.ChangeStatus request) {
		SupportCase current = require(id);
		if (mapper.updateStatus(id, request.status().name(), request.version()) == 0) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Yêu cầu vừa được cập nhật ở nơi khác. Hãy tải lại.");
		}
		audit.record(AuditAction.SUPPORT_CASE_STATUS_CHANGED, id, current.tenantId, current.status, request.status().name(), null);
		return detail(id);
	}

	private SupportCase require(UUID id) {
		return mapper.findById(id).orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy yêu cầu hỗ trợ."));
	}

	private static SupportResponses.Item item(SupportCase c) {
		return new SupportResponses.Item(c.id, c.tenantId, c.tenantName, c.title, c.status, c.createdByName, c.createdAt, c.updatedAt, c.version);
	}

	private static UUID currentActor() {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		return authentication != null && authentication.getPrincipal() instanceof AuthenticatedUser user ? user.userId() : null;
	}

}
