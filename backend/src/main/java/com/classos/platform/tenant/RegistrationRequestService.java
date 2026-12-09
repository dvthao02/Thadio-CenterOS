package com.classos.platform.tenant;

import java.time.Clock;
import java.time.OffsetDateTime;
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
import com.classos.identity.account.IdentifierNormalizer;
import com.classos.tenancy.registry.Tenant;
import com.classos.tenancy.registry.TenantMapper;

/**
 * Đăng ký dùng thử từ trang công khai. Gửi đăng ký KHÔNG tạo tài khoản hay trung tâm nào; chỉ khi người của ClassOS duyệt.
 * Duyệt tạo trung tâm và đóng đăng ký trong CÙNG transaction nên không có hai người duyệt trùng một đăng ký.
 */
@Service
@Profile("!migrate-platform")
class RegistrationRequestService {

	/** Chặn bảng bị bơm đầy qua endpoint công khai; vượt thì người đăng ký được bảo liên hệ trực tiếp. */
	static final int MAX_PENDING = 200;
	private static final int MAX_PAGE_SIZE = 100;

	private final RegistrationRequestMapper mapper;
	private final TenantRegistrationService registration;
	private final TenantMapper tenants;
	private final AuditService audit;
	private final Clock clock;

	RegistrationRequestService(RegistrationRequestMapper mapper, TenantRegistrationService registration, TenantMapper tenants, AuditService audit,
			Clock clock) {
		this.mapper = mapper;
		this.registration = registration;
		this.tenants = tenants;
		this.audit = audit;
		this.clock = clock;
	}

	/** Trả lời như nhau dù số này đã đăng ký hay chưa. */
	@Transactional(transactionManager = "platformTransactionManager")
	void submit(RegistrationPayloads.Submit request) {
		String phone = IdentifierNormalizer.phone(request.phone())
				.orElseThrow(() -> new ApiException(ErrorCode.VALIDATION_FAILED, "Số điện thoại chưa đúng. Nhập số di động 10 số, ví dụ 0901234567."));
		String email = blankToNull(request.email());
		if (email != null) {
			email = IdentifierNormalizer.email(email)
					.orElseThrow(() -> new ApiException(ErrorCode.VALIDATION_FAILED, "Email chưa đúng."));
		}
		if (mapper.count("PENDING") >= MAX_PENDING) {
			throw new ApiException(ErrorCode.RATE_LIMITED, "Đang có quá nhiều đăng ký chờ duyệt. Vui lòng liên hệ trực tiếp với ClassOS.");
		}
		mapper.insertIfNotPending(request.centerName().strip(), request.contactName().strip(), phone, email, blankToNull(request.note()));
	}

	@Transactional(transactionManager = "platformTransactionManager", readOnly = true)
	PageResponse<RegistrationPayloads.Item> list(String status, int page, int size) {
		if (!status.equals("PENDING") && !status.equals("APPROVED") && !status.equals("REJECTED")) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "Trạng thái không hợp lệ.");
		}
		if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "Tham số phân trang không hợp lệ: page >= 0 và 1 <= size <= " + MAX_PAGE_SIZE + ".");
		}
		return new PageResponse<>(mapper.list(status, size, (long) page * size).stream().map(RegistrationRequestService::item).toList(),
				page, size, mapper.count(status));
	}

	/** Không có transaction ở đây: TenantRegistrationService mở transaction cho mỗi lần thử và gọi lại bên trong nó. */
	TenantDetailResponse approve(UUID id, CreateTenantRequest request) {
		RegistrationRequestRow pending = requirePending(id);
		UUID actor = currentActor();
		return registration.create(request, tenantId -> {
			if (mapper.approve(id, tenantId, actor) == 0) {
				throw alreadyDecided();
			}
			Tenant tenant = tenants.findById(tenantId).orElseThrow();
			tenants.updateProfile(tenantId, tenant.getVersion(), tenant.getName(), pending.contactName, pending.phone, pending.email,
					OffsetDateTime.now(clock));
			audit.record(AuditAction.REGISTRATION_APPROVED, id, tenantId, "PENDING", "APPROVED", null);
		});
	}

	@Transactional(transactionManager = "platformTransactionManager")
	void reject(UUID id, RegistrationPayloads.RejectReason reason) {
		requirePending(id);
		if (mapper.reject(id, reason.name(), currentActor()) == 0) {
			throw alreadyDecided();
		}
		audit.record(AuditAction.REGISTRATION_REJECTED, id, null, "PENDING", "REJECTED:" + reason.name(), null);
	}

	private RegistrationRequestRow requirePending(UUID id) {
		RegistrationRequestRow row = mapper.find(id)
				.orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy đăng ký."));
		if (!"PENDING".equals(row.status)) {
			throw alreadyDecided();
		}
		return row;
	}

	private static ApiException alreadyDecided() {
		return new ApiException(ErrorCode.RESOURCE_CONFLICT, "Đăng ký này đã được xử lý. Hãy tải lại danh sách.");
	}

	private static RegistrationPayloads.Item item(RegistrationRequestRow r) {
		return new RegistrationPayloads.Item(r.id, r.centerName, r.contactName, r.phone, r.email, r.note, r.status, r.reason, r.tenantId, r.createdAt,
				r.decidedAt, r.decidedByName, "PENDING".equals(r.status) ? r.existingAccountName : null);
	}

	private static String blankToNull(String value) {
		return value == null || value.isBlank() ? null : value.strip();
	}

	private static UUID currentActor() {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		return authentication != null && authentication.getPrincipal() instanceof AuthenticatedUser user ? user.userId() : null;
	}

}
