package com.classos.platform.tenant;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.classos.tenancy.registry.TenantMapper;
import com.classos.tenancy.registry.TenantStatus;
import com.classos.tenancy.registry.Tenant;
import com.classos.common.error.ApiException;
import com.classos.common.error.ErrorCode;
import com.classos.common.web.PageResponse;
import com.classos.audit.AuditAction;
import com.classos.audit.AuditService;
import com.classos.audit.ReasonCode;
import com.classos.platform.membership.MembershipMapper;
import com.classos.platform.provisioning.ProvisionJobMapper;

// Cần mapper runtime nên không nạp trong tiến trình migration (profile migrate-platform).
@Service
@Profile("!migrate-platform")
public class TenantService {

	public static final int MAX_PAGE_SIZE = 100;

	private final TenantMapper tenantMapper;
	private final MembershipMapper membershipMapper;
	private final TenantConverter converter;
	private final ProvisionJobMapper provisionJobMapper;
	private final AuditService auditService;
	private final Clock clock;

	TenantService(TenantMapper tenantMapper, MembershipMapper membershipMapper, TenantConverter converter,
			ProvisionJobMapper provisionJobMapper, AuditService auditService, Clock clock) {
		this.tenantMapper = tenantMapper;
		this.membershipMapper = membershipMapper;
		this.converter = converter;
		this.provisionJobMapper = provisionJobMapper;
		this.auditService = auditService;
		this.clock = clock;
	}

	@Transactional(readOnly = true, transactionManager = "platformTransactionManager")
	public Tenant getTenant(UUID id) {
		return tenantMapper.findById(id)
				.orElseThrow(() -> new ApiException(ErrorCode.TENANT_NOT_FOUND, "Không tìm thấy tổ chức."));
	}

	@Transactional(readOnly = true, transactionManager = "platformTransactionManager")
	public TenantDetailResponse getDetail(UUID id) {
		return detailOf(getTenant(id));
	}

	/** Phân trang bắt buộc có giới hạn: không bao giờ trả toàn bộ bảng. {@code status} rỗng thì không lọc. */
	@Transactional(readOnly = true, transactionManager = "platformTransactionManager")
	public PageResponse<TenantResponse> listTenants(TenantStatus status, int page, int size) {
		if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED,
					"Tham số phân trang không hợp lệ: page >= 0 và 1 <= size <= " + MAX_PAGE_SIZE + ".");
		}
		List<TenantResponse> items = tenantMapper.list(status, size, (long) page * size).stream()
				.map(converter::toResponse).toList();
		return new PageResponse<>(items, page, size, tenantMapper.count(status));
	}

	/**
	 * Đổi trạng thái theo bảng chuyển hợp lệ. Dùng so-sánh-và-đặt nguyên tử: hai thao tác đồng thời trên cùng
	 * tổ chức thì chỉ một thao tác thắng, thao tác còn lại nhận 409. Audit ghi cùng transaction.
	 */
	@Transactional(transactionManager = "platformTransactionManager")
	public TenantDetailResponse changeStatus(UUID id, TenantAction action, ReasonCode reason) {
		Tenant tenant = getTenant(id);
		TenantStatus current = tenant.getStatus();
		if (!action.isAllowedFrom(current)) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT,
					"Không thể thực hiện thao tác này khi tổ chức đang ở trạng thái " + current + ".");
		}
		int changed = tenantMapper.updateStatusIfCurrent(id, current, action.target(), OffsetDateTime.now(clock));
		if (changed == 0) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT,
					"Trạng thái tổ chức vừa được thay đổi bởi thao tác khác. Hãy tải lại và thử lại.");
		}
		auditService.record(action.auditAction(), id, id, current.name(), action.target().name(), reason);
		return detailOf(getTenant(id));
	}

	/**
	 * Thử lại việc tạo schema của tổ chức đang FAILED: FAILED sang PROVISIONING và tạo job mới (worker sẽ nhận). Không xóa
	 * schema nào; worker chạy lại các bước idempotent. Tổ chức ở trạng thái khác nhận 409.
	 */
	@Transactional(transactionManager = "platformTransactionManager")
	public TenantDetailResponse retryProvisioning(UUID id) {
		Tenant tenant = getTenant(id);
		if (tenant.getStatus() != TenantStatus.FAILED) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT,
					"Chỉ thử lại được khi việc tạo tổ chức đã thất bại (FAILED); hiện đang ở trạng thái " + tenant.getStatus() + ".");
		}
		int changed = tenantMapper.updateStatusIfCurrent(id, TenantStatus.FAILED, TenantStatus.PROVISIONING, OffsetDateTime.now(clock));
		if (changed == 0) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT,
					"Trạng thái tổ chức vừa được thay đổi bởi thao tác khác. Hãy tải lại và thử lại.");
		}
		provisionJobMapper.insertPending(UUID.randomUUID(), id);
		auditService.record(AuditAction.TENANT_PROVISION_RETRIED, id, id, TenantStatus.FAILED.name(),
				TenantStatus.PROVISIONING.name(), null);
		return detailOf(getTenant(id));
	}

	private TenantDetailResponse detailOf(Tenant tenant) {
		List<TenantDetailResponse.OwnerResponse> owners = membershipMapper.findActiveOwners(tenant.getId()).stream()
				.map(converter::toOwnerResponse).toList();
		TenantDetailResponse.ProvisioningResponse provisioning = provisionJobMapper.findLatestByTenant(tenant.getId())
				.map(converter::toProvisioningResponse).orElse(null);
		return TenantDetailResponse.of(converter.toResponse(tenant), owners, provisioning);
	}

}
