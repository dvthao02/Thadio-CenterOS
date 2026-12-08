package com.classos.platform.tenant;

import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.classos.tenancy.registry.TenantMapper;
import com.classos.tenancy.registry.TenantStatus;
import com.classos.tenancy.registry.Tenant;
import com.classos.common.error.ApiException;
import com.classos.common.error.ErrorCode;
import com.classos.common.persistence.LikeTerms;
import com.classos.common.web.PageResponse;
import com.classos.audit.AuditAction;
import com.classos.audit.AuditService;
import com.classos.audit.ReasonCode;
import com.classos.identity.account.IdentifierNormalizer;
import com.classos.identity.membership.MembershipMapper;
import com.classos.platform.provisioning.ProvisionJobMapper;
import com.classos.platform.provisioning.SchemaStateMapper;
import com.classos.platform.provisioning.TenantSchemaCatalog;

// Cần mapper runtime nên không nạp trong tiến trình migration (profile migrate-platform).
@Service
@Profile("!migrate-platform")
public class TenantService {

	public static final int MAX_PAGE_SIZE = 100;
	// Ngày hết hạn thuê bao tính theo giờ Việt Nam, cùng quy tắc với SubscriptionService.
	private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

	private final TenantMapper tenantMapper;
	private final MembershipMapper membershipMapper;
	private final TenantConverter converter;
	private final ProvisionJobMapper provisionJobMapper;
	private final AuditService auditService;
	private final Clock clock;
	private final TenantDirectoryMapper directoryMapper;
	private final SchemaStateMapper schemaStates;
	private final TenantSchemaCatalog schemaCatalog;

	TenantService(TenantMapper tenantMapper, MembershipMapper membershipMapper, TenantConverter converter,
			ProvisionJobMapper provisionJobMapper, AuditService auditService, Clock clock,
			TenantDirectoryMapper directoryMapper, SchemaStateMapper schemaStates, TenantSchemaCatalog schemaCatalog) {
		this.tenantMapper = tenantMapper;
		this.membershipMapper = membershipMapper;
		this.converter = converter;
		this.provisionJobMapper = provisionJobMapper;
		this.auditService = auditService;
		this.clock = clock;
		this.directoryMapper = directoryMapper;
		this.schemaStates = schemaStates;
		this.schemaCatalog = schemaCatalog;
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

	/** Phân trang bắt buộc có giới hạn: không bao giờ trả toàn bộ bảng. {@code status}, {@code query} rỗng thì không lọc. */
	@Transactional(readOnly = true, transactionManager = "platformTransactionManager")
	public PageResponse<TenantListItem> listTenants(TenantStatus status, String query, TenantSort sort, int page, int size) {
		if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED,
					"Tham số phân trang không hợp lệ: page >= 0 và 1 <= size <= " + MAX_PAGE_SIZE + ".");
		}
		if (query != null && query.length() > LikeTerms.MAX_LENGTH) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "Từ khóa tìm kiếm quá dài.");
		}
		LikeTerms terms = LikeTerms.of(query);
		List<TenantListItem> items = directoryMapper.search(status, terms.text(), terms.slug(), terms.digits(),
				sort.name(), LocalDate.now(clock.withZone(ZONE)), size, (long) page * size)
				.stream().map(converter::toListItem).toList();
		return new PageResponse<>(items, page, size, directoryMapper.count(status, terms.text(), terms.slug(), terms.digits()));
	}

	/** Sửa tên và liên hệ. Giá trị liên hệ không ghi vào audit. */
	@Transactional(transactionManager = "platformTransactionManager")
	public TenantDetailResponse updateProfile(UUID id, UpdateTenantRequest request) {
		Tenant tenant = getTenant(id);
		if (tenant.getStatus() == TenantStatus.ARCHIVED) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Tổ chức đã lưu trữ nên không sửa được.");
		}
		if (tenant.getVersion() != request.version()) {
			throw staleVersion();
		}
		String name = request.name().trim();
		String contactName = blankToNull(request.contactName());
		String contactPhone = contactPhone(request.contactPhone());
		String contactEmail = contactEmail(request.contactEmail());
		boolean isRenamed = !name.equals(tenant.getName());
		boolean isContactChanged = !Objects.equals(contactName, tenant.getContactName())
				|| !Objects.equals(contactPhone, tenant.getContactPhone())
				|| !Objects.equals(contactEmail, tenant.getContactEmail());
		if (!isRenamed && !isContactChanged) {
			return detailOf(tenant);
		}
		if (tenantMapper.updateProfile(id, tenant.getVersion(), name, contactName, contactPhone, contactEmail,
				OffsetDateTime.now(clock)) == 0) {
			throw staleVersion();
		}
		auditService.record(AuditAction.TENANT_UPDATED, id, id, isRenamed ? tenant.getName() : null,
				isRenamed ? name : "contact", null);
		return detailOf(getTenant(id));
	}

	private static ApiException staleVersion() {
		return new ApiException(ErrorCode.RESOURCE_CONFLICT, "Tổ chức vừa được thay đổi. Hãy tải lại và thử lại.");
	}

	private static String blankToNull(String value) {
		return value == null || value.isBlank() ? null : value.trim();
	}

	// Số liên hệ có thể là máy bàn nên không ép theo quy tắc số đăng nhập.
	private static String contactPhone(String raw) {
		String value = blankToNull(raw);
		if (value != null && (!value.matches("^[0-9+ .()-]{6,30}$") || value.replaceAll("[^0-9]", "").length() < 6)) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "Số điện thoại liên hệ không hợp lệ.");
		}
		return value;
	}

	private static String contactEmail(String raw) {
		String value = blankToNull(raw);
		if (value == null) {
			return null;
		}
		return IdentifierNormalizer.email(value)
				.orElseThrow(() -> new ApiException(ErrorCode.VALIDATION_FAILED, "Email liên hệ không hợp lệ."));
	}

	/**
	 * Đổi trạng thái theo bảng chuyển hợp lệ. Dùng so-sánh-và-đặt nguyên tử: hai thao tác đồng thời trên cùng
	 * tổ chức thì chỉ một thao tác thắng, thao tác còn lại nhận 409. Audit ghi cùng transaction. Mở lại còn đòi database
	 * của tổ chức đúng phiên bản của bản ứng dụng đang chạy; chưa ghi nhận được phiên bản thì cũng từ chối.
	 */
	@Transactional(transactionManager = "platformTransactionManager")
	public TenantDetailResponse changeStatus(UUID id, TenantAction action, ReasonCode reason) {
		Tenant tenant = getTenant(id);
		TenantStatus current = tenant.getStatus();
		if (!action.isAllowedFrom(current)) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT,
					"Không thể thực hiện thao tác này khi tổ chức đang ở trạng thái " + current + ".");
		}
		if (action == TenantAction.REACTIVATE && !schemaCatalog.isCurrent(schemaStates.find(id))) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT,
					"Chưa mở lại được: database của trung tâm chưa đúng phiên bản. Hãy cập nhật database rồi thử lại.");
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
		return TenantDetailResponse.of(tenant, owners, provisioning);
	}

}
