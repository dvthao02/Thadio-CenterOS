package com.classos.platform.subscription;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.classos.audit.AuditAction;
import com.classos.audit.AuditService;
import com.classos.common.auth.AuthenticatedUser;
import com.classos.common.csv.CsvFile;
import com.classos.common.csv.CsvWriter;
import com.classos.common.error.ApiException;
import com.classos.common.error.ErrorCode;
import com.classos.common.web.PageResponse;
import com.classos.platform.subscription.SubscriptionResponses.PlanResponse;
import com.classos.platform.subscription.SubscriptionResponses.SubscriptionItem;
import com.classos.platform.subscription.SubscriptionResponses.SubscriptionOverviewItem;
import com.classos.platform.subscription.SubscriptionResponses.SubscriptionView;
import com.classos.tenancy.TenantPlan;
import com.classos.tenancy.registry.Tenant;
import com.classos.tenancy.registry.TenantMapper;
import com.classos.tenancy.registry.TenantStatus;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Thuê bao ClassOS của từng tổ chức (M10): dùng thử khi đăng ký (số ngày và gói lấy từ Cài đặt), kích hoạt/ngừng thủ công bởi quản trị platform.
 * "Hết hạn" là trạng thái SUY RA từ ngày (không cần job nền): tổ chức hết hạn hoặc bị ngừng về hạn mức gói miễn phí, KHÔNG mất dữ liệu (BR-011).
 */
@Service
@Profile("!migrate-platform")
public class SubscriptionService implements TenantPlan {

	static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
	static final String FREE = "FREE";
	private static final int MAX_TRIAL_DAYS = 90;
	private static final int MAX_PAGE_SIZE = 100;
	static final int MAX_EXPORT_ROWS = 5000;
	private static final Map<String, String> TENANT_STATUS_LABELS = Map.of("PROVISIONING", "Đang khởi tạo", "ACTIVE", "Hoạt động",
			"FAILED", "Khởi tạo lỗi", "SUSPENDED", "Tạm khóa", "ARCHIVED", "Lưu trữ");
	private static final Map<String, String> STATE_LABELS = Map.of("TRIAL", "Dùng thử", "ACTIVE", "Đang dùng", "EXPIRED", "Hết hạn", "NONE", "Chưa có gói");

	private final SubscriptionMapper mapper;
	private final TenantMapper tenants;
	private final AuditService audit;
	private final Clock clock;

	SubscriptionService(SubscriptionMapper mapper, TenantMapper tenants, AuditService audit, Clock clock) {
		this.mapper = mapper;
		this.tenants = tenants;
		this.audit = audit;
		this.clock = clock;
	}

	@Transactional(transactionManager = "platformTransactionManager", readOnly = true)
	public List<PlanResponse> plans() {
		return mapper.listPlans().stream().map(SubscriptionService::planResponse).toList();
	}

	@Transactional(transactionManager = "platformTransactionManager", readOnly = true)
	public PageResponse<SubscriptionOverviewItem> overview(SubscriptionFilter filter, int page, int size) {
		if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "Tham số phân trang không hợp lệ: page >= 0 và 1 <= size <= " + MAX_PAGE_SIZE + ".");
		}
		String name = filter == null ? null : filter.name();
		LocalDate today = today();
		LocalDate expiringUntil = expiringUntil(today);
		return new PageResponse<>(items(name, today, size, (long) page * size), page, size, mapper.countOverview(name, today, expiringUntil));
	}

	/** Số trung tâm khớp một bộ lọc; cùng truy vấn với danh sách nên bấm vào số nào cũng ra đúng bấy nhiêu dòng. */
	@Transactional(transactionManager = "platformTransactionManager", readOnly = true)
	public long count(SubscriptionFilter filter) {
		LocalDate today = today();
		return mapper.countOverview(filter.name(), today, expiringUntil(today));
	}

	/** Thuê bao còn hiệu lực, có ngày hết hạn, hết sớm nhất trước. */
	@Transactional(transactionManager = "platformTransactionManager", readOnly = true)
	public List<SubscriptionOverviewItem> upcoming(int limit) {
		return items("UPCOMING", today(), limit, 0);
	}

	private List<SubscriptionOverviewItem> items(String filter, LocalDate today, int limit, long offset) {
		return mapper.overview(filter, today, expiringUntil(today), limit, offset).stream()
				.map(row -> new SubscriptionOverviewItem(row.tenantId, row.tenantName, row.slug, row.tenantStatus, row.planCode, row.planName, row.state, row.endsOn,
						row.endsOn == null || row.endsOn.isBefore(today) ? null : ChronoUnit.DAYS.between(today, row.endsOn) + 1,
						row.contactName, row.contactPhone))
				.toList();
	}

	/** Gọi khi đăng ký tổ chức, trong cùng transaction với việc tạo tenant: không có tổ chức nào thiếu thuê bao dùng thử. */
	@Transactional(transactionManager = "platformTransactionManager", propagation = Propagation.MANDATORY)
	public void startTrial(UUID tenantId) {
		LocalDate today = today();
		BillingSettings settings = mapper.findSettings();
		LocalDate endsOn = today.plusDays(settings.trialDays);
		UUID id = mapper.insert(tenantId, settings.trialPlanCode, "TRIAL", today, endsOn, "Dùng thử khi đăng ký", null);
		audit.record(AuditAction.SUBSCRIPTION_CHANGED, id, tenantId, null, describe("TRIAL", settings.trialPlanCode, endsOn), null);
	}

	@Transactional(transactionManager = "platformTransactionManager", readOnly = true)
	public SubscriptionView view(UUID tenantId) {
		requireTenant(tenantId);
		return build(tenantId);
	}

	/** Kích hoạt hoặc đổi gói thủ công: thuê bao sống hiện có được kết thúc (ENDED) và thay bằng thuê bao mới, cùng transaction, có audit. */
	@Transactional(transactionManager = "platformTransactionManager")
	public SubscriptionView set(UUID tenantId, SubscriptionRequest request) {
		Tenant tenant = requireTenant(tenantId);
		if (tenant.getStatus() == TenantStatus.ARCHIVED) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Tổ chức đã lưu trữ, không đổi gói được.");
		}
		Plan plan = mapper.findPlan(request.planCode())
				.orElseThrow(() -> new ApiException(ErrorCode.VALIDATION_FAILED, "Gói dịch vụ không tồn tại: " + request.planCode()));
		requireSellable(plan, mapper.lockLive(tenantId).orElse(null));
		LocalDate today = today();
		if (request.status() == SubscriptionStatus.TRIAL) {
			if (request.endsOn() == null || request.endsOn().isBefore(today) || request.endsOn().isAfter(today.plusDays(MAX_TRIAL_DAYS))) {
				throw new ApiException(ErrorCode.VALIDATION_FAILED, "Dùng thử cần ngày hết hạn từ hôm nay đến tối đa " + MAX_TRIAL_DAYS + " ngày sau.");
			}
		}
		else if (request.endsOn() != null && request.endsOn().isBefore(today)) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "Ngày hết hạn không được ở quá khứ.");
		}
		String before = mapper.lockLive(tenantId).map(live -> {
			mapper.closeLive(live.id, "ENDED");
			return describe(live.status, live.planCode, live.endsOn);
		}).orElse(null);
		UUID id = mapper.insert(tenantId, request.planCode(), request.status().name(), today, request.endsOn(), blankToNull(request.note()), currentActor());
		audit.record(AuditAction.SUBSCRIPTION_CHANGED, id, tenantId, before, describe(request.status().name(), request.planCode(), request.endsOn()), null);
		return build(tenantId);
	}

	/** Ngừng thuê bao: tổ chức về hạn mức gói miễn phí, dữ liệu giữ nguyên. */
	@Transactional(transactionManager = "platformTransactionManager")
	public SubscriptionView cancel(UUID tenantId) {
		requireTenant(tenantId);
		var live = mapper.lockLive(tenantId).orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_CONFLICT, "Tổ chức không có thuê bao đang hoạt động."));
		mapper.closeLive(live.id, "CANCELLED");
		audit.record(AuditAction.SUBSCRIPTION_CANCELLED, live.id, tenantId, describe(live.status, live.planCode, live.endsOn), "CANCELLED", null);
		return build(tenantId);
	}

	/** Gói đã ngừng bán không chọn mới được; trung tâm đang giữ gói đó vẫn đổi hạn và gia hạn bình thường. */
	static void requireSellable(Plan plan, Subscription live) {
		if (!plan.isActive && (live == null || !plan.code.equals(live.planCode))) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "Gói " + plan.name + " đã ngừng bán, chỉ trung tâm đang dùng mới gia hạn được.");
		}
	}

	/** Danh sách gói của các trung tâm kèm liên hệ để gọi nhắc; có dữ liệu liên hệ nên mỗi lần xuất đều ghi nhật ký. */
	@Transactional(transactionManager = "platformTransactionManager")
	public CsvFile export(SubscriptionFilter filter) {
		String name = filter == null ? null : filter.name();
		LocalDate today = today();
		long total = mapper.countOverview(name, today, expiringUntil(today));
		if (total > MAX_EXPORT_ROWS) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "Có " + total + " dòng, vượt " + MAX_EXPORT_ROWS + ". Hãy lọc bớt rồi xuất lại.");
		}
		CsvWriter csv = new CsvWriter().row(List.of("Trung tâm", "Đường dẫn", "Trạng thái trung tâm", "Gói", "Trạng thái gói", "Hết hạn", "Còn (ngày)",
				"Người liên hệ", "Số điện thoại"));
		for (SubscriptionOverviewItem item : items(name, today, MAX_EXPORT_ROWS, 0)) {
			csv.row(Arrays.asList(item.tenantName(), item.slug(), TENANT_STATUS_LABELS.getOrDefault(item.tenantStatus(), item.tenantStatus()), item.planName(),
					STATE_LABELS.getOrDefault(item.state(), item.state()), item.endsOn(),
					item.daysLeft() == null ? null : CsvWriter.number(String.valueOf(item.daysLeft())), item.contactName(), phoneForSheet(item.contactPhone())));
		}
		audit.record(AuditAction.CENTER_LIST_EXPORTED, UUID.nameUUIDFromBytes("export:centers".getBytes(StandardCharsets.UTF_8)), null, null,
				"rows=" + total + ":state=" + (name == null ? "ALL" : name), null);
		return new CsvFile("trung-tam-" + today + ".csv", csv.toBytes());
	}

	/** Bảng tính coi chuỗi toàn chữ số là số và làm mất số 0 đầu, còn dấu + bị hiểu là công thức: ghi dạng 0901 234567. */
	private static String phoneForSheet(String phone) {
		if (phone == null) {
			return null;
		}
		String local = phone.startsWith("+84") ? "0" + phone.substring(3) : phone;
		return local.matches("0[0-9]{8,10}") ? local.substring(0, 4) + " " + local.substring(4) : local;
	}

	@Override
	@Transactional(transactionManager = "platformTransactionManager", readOnly = true)
	public Snapshot current(UUID tenantId) {
		return effective(mapper.findLive(tenantId).orElse(null));
	}

	private SubscriptionView build(UUID tenantId) {
		var live = mapper.findLive(tenantId).orElse(null);
		return new SubscriptionView(tenantId, live == null ? null : item(live), effective(live), mapper.history(tenantId).stream().map(SubscriptionService::item).toList());
	}

	private Snapshot effective(Subscription live) {
		if (live != null && (live.endsOn == null || !live.endsOn.isBefore(today()))) {
			return new Snapshot(live.planCode, live.planName, live.status, live.endsOn, live.studentLimit);
		}
		var free = mapper.findPlan(FREE).orElseThrow(() -> new IllegalStateException("Thiếu gói FREE trong platform.plans"));
		return new Snapshot(free.code, free.name, live == null ? "NONE" : "EXPIRED", live == null ? null : live.endsOn, free.studentLimit);
	}

	private Tenant requireTenant(UUID tenantId) {
		return tenants.findById(tenantId).orElseThrow(() -> new ApiException(ErrorCode.TENANT_NOT_FOUND, "Không tìm thấy tổ chức."));
	}

	/** "Sắp hết hạn": còn tối đa chừng này ngày, tính cả hôm nay. */
	public int expiringDays() {
		return mapper.findSettings().expiringDays;
	}

	private LocalDate expiringUntil(LocalDate today) {
		return today.plusDays(expiringDays() - 1);
	}

	static PlanResponse planResponse(Plan p) {
		return new PlanResponse(p.code, p.name, p.studentLimit, p.monthlyPrice.toPlainString(), p.version, p.isActive);
	}

	private LocalDate today() {
		return LocalDate.now(clock.withZone(ZONE));
	}

	private static SubscriptionItem item(Subscription s) {
		return new SubscriptionItem(s.id, s.planCode, s.planName, s.status, s.startedOn, s.endsOn, s.note);
	}

	private static String describe(String status, String planCode, LocalDate endsOn) {
		return status + ":" + planCode + ":" + (endsOn == null ? "no-end" : endsOn);
	}

	private static String blankToNull(String value) {
		return value == null || value.isBlank() ? null : value.strip();
	}

	private static UUID currentActor() {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		return authentication != null && authentication.getPrincipal() instanceof AuthenticatedUser user ? user.userId() : null;
	}

}
