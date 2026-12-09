package com.classos.platform.care;

import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DataAccessException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.TransactionException;
import org.springframework.transaction.annotation.Transactional;

import com.classos.audit.AuditAction;
import com.classos.audit.AuditService;
import com.classos.common.auth.AuthenticatedUser;
import com.classos.common.error.ApiException;
import com.classos.common.error.ErrorCode;
import com.classos.tenancy.TenantPlan;
import com.classos.tenancy.TenantUsage;
import com.classos.tenancy.registry.Tenant;
import com.classos.tenancy.registry.TenantMapper;
import com.classos.tenancy.registry.TenantStatus;

/** Chăm sóc khách: ghi chú, lịch hẹn gọi lại và mức dùng của trung tâm. Audit không chép nội dung ghi chú. */
@Service
@Profile("!migrate-platform")
class CareService {

	private static final Logger log = LoggerFactory.getLogger(CareService.class);
	private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
	private static final int NOTE_LIMIT = 100;
	private static final int DUE_LIMIT = 20;
	private static final int CUSTOMER_LIMIT = 200;
	private static final int SESSION_DAYS = 30;
	private static final int INVOICE_DAYS = 60;

	private final CareMapper mapper;
	private final TenantMapper tenants;
	private final TenantPlan plan;
	private final ObjectProvider<TenantUsage> usage;
	private final AuditService audit;
	private final Clock clock;

	CareService(CareMapper mapper, TenantMapper tenants, TenantPlan plan, ObjectProvider<TenantUsage> usage, AuditService audit, Clock clock) {
		this.mapper = mapper;
		this.tenants = tenants;
		this.plan = plan;
		this.usage = usage;
		this.audit = audit;
		this.clock = clock;
	}

	@Transactional(readOnly = true, transactionManager = "platformTransactionManager")
	List<CareResponses.Note> notes(UUID tenantId) {
		requireTenant(tenantId);
		return mapper.byTenant(tenantId, NOTE_LIMIT).stream().map(CareService::response).toList();
	}

	@Transactional(transactionManager = "platformTransactionManager")
	CareResponses.Note add(UUID tenantId, CareRequests.Create request) {
		requireTenant(tenantId);
		LocalDate followUpOn = request.followUpOn();
		if (followUpOn != null && (followUpOn.isBefore(today()) || followUpOn.isAfter(today().plusYears(2)))) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "Ngày hẹn phải từ hôm nay và trong vòng 2 năm.");
		}
		UUID id = mapper.insert(tenantId, request.body().strip(), followUpOn, currentActor());
		audit.record(AuditAction.CARE_NOTE_CREATED, id, tenantId, null, followUpOn == null ? null : followUpOn.toString(), null);
		return response(mapper.findById(id).orElseThrow());
	}

	@Transactional(transactionManager = "platformTransactionManager")
	CareResponses.Note complete(UUID id) {
		CareNote note = mapper.findById(id).orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy ghi chú."));
		if (mapper.markDone(id, currentActor()) == 0) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Ghi chú không có lịch hẹn đang chờ.");
		}
		audit.record(AuditAction.CARE_FOLLOW_UP_DONE, id, note.tenantId, null, null, null);
		return response(mapper.findById(id).orElseThrow());
	}

	@Transactional(readOnly = true, transactionManager = "platformTransactionManager")
	CareResponses.Due due() {
		LocalDate today = today();
		return new CareResponses.Due(mapper.due(today, DUE_LIMIT).stream().map(CareService::response).toList(), mapper.countDue(today));
	}

	// Không bọc transaction platform: đếm học viên mở transaction tenant riêng.
	CareResponses.Usage usage(UUID tenantId) {
		Tenant tenant = requireTenant(tenantId);
		TenantPlan.Snapshot current = plan.current(tenantId);
		return new CareResponses.Usage(activeStudents(tenant), current.studentLimit(), current.planName(), mapper.countActiveMembers(tenantId),
				mapper.lastMemberSignIn(tenantId));
	}

	/** Không bọc transaction platform: mỗi trung tâm được đếm trong transaction tenant riêng. */
	CareResponses.Customers customers() {
		OffsetDateTime now = OffsetDateTime.now(clock);
		List<CustomerRow> rows = mapper.activeCustomers(CUSTOMER_LIMIT + 1);
		List<CareResponses.Customer> items = rows.stream().limit(CUSTOMER_LIMIT).map(row -> customer(row, now))
				.sorted(Comparator.comparing(CareResponses.Customer::stage)).toList();
		return new CareResponses.Customers(items, rows.size() > CUSTOMER_LIMIT);
	}

	private CareResponses.Customer customer(CustomerRow row, OffsetDateTime now) {
		TenantUsage.Activity activity = activity(row.getTenantId(), now);
		return new CareResponses.Customer(row.getTenantId(), row.getName(), row.getCreatedAt(), row.getContactName(), row.getContactPhone(),
				row.getLastStaffSignInAt(), activity == null ? null : activity.activeStudents(), activity == null ? null : activity.activeClasses(),
				activity == null ? null : activity.completedSessions(), activity == null ? null : activity.issuedInvoices(),
				CustomerStage.of(activity, row.getLastStaffSignInAt(), now));
	}

	private TenantUsage.Activity activity(UUID tenantId, OffsetDateTime now) {
		TenantUsage provider = usage.getIfAvailable();
		if (provider == null) {
			return null;
		}
		try {
			return provider.activity(tenantId, now.minusDays(SESSION_DAYS), now.minusDays(INVOICE_DAYS));
		}
		catch (DataAccessException | TransactionException failure) {
			log.warn("Không đọc được mức dùng của tenant {}", tenantId, failure);
			return null;
		}
	}

	private Long activeStudents(Tenant tenant) {
		TenantUsage provider = usage.getIfAvailable();
		if (provider == null || tenant.getStatus() != TenantStatus.ACTIVE) {
			return null;
		}
		try {
			return provider.activeStudents(tenant.getId());
		}
		catch (DataAccessException | TransactionException failure) {
			// Schema hỏng hoặc chưa nâng cấp: vẫn trả phần còn lại của hồ sơ. Trang Database là nơi xử lý.
			log.warn("Không đếm được học viên của tenant {}", tenant.getId(), failure);
			return null;
		}
	}

	private Tenant requireTenant(UUID tenantId) {
		return tenants.findById(tenantId).orElseThrow(() -> new ApiException(ErrorCode.TENANT_NOT_FOUND, "Không tìm thấy tổ chức."));
	}

	private LocalDate today() {
		return LocalDate.now(clock.withZone(ZONE));
	}

	private static CareResponses.Note response(CareNote n) {
		return new CareResponses.Note(n.id, n.tenantId, n.tenantName, n.contactName, n.contactPhone, n.body, n.followUpOn, n.doneAt,
				n.createdByName, n.createdAt);
	}

	private static UUID currentActor() {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		return authentication != null && authentication.getPrincipal() instanceof AuthenticatedUser user ? user.userId() : null;
	}

}
