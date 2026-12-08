package com.classos.platform.subscription;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;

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
import com.classos.platform.subscription.SaasPaymentResponses.PaymentItem;
import com.classos.platform.subscription.SaasPaymentResponses.PaymentPage;
import com.classos.platform.subscription.SaasPaymentResponses.Preview;
import com.classos.platform.subscription.SaasPaymentResponses.VoidResult;
import com.classos.tenancy.registry.Tenant;
import com.classos.tenancy.registry.TenantMapper;
import com.classos.tenancy.registry.TenantStatus;

/**
 * Ghi thu thuê bao ClassOS và gia hạn gói trong CÙNG một transaction. Quy tắc gia hạn:
 * cùng gói và còn hạn thì cộng nối tiếp vào ngày hết hạn; còn lại tính từ hôm nay. Ngày hết hạn tính cả ngày đó.
 * Ghi sai thì hủy (không xóa): nếu gói do khoản đó tạo ra vẫn đang áp dụng thì trả về đúng gói trước đó.
 */
@Service
@Profile("!migrate-platform")
public class SaasPaymentService {

	private static final Pattern IDEMPOTENCY_KEY = Pattern.compile("[A-Za-z0-9_.:-]{8,100}");
	private static final int MAX_PAGE_SIZE = 100;
	/** Cho phép ghi bù khoản đã nhận trước đó, nhưng không quá một năm để chặn gõ nhầm năm. */
	private static final int MAX_BACKDATE_DAYS = 366;

	private final SaasPaymentMapper payments;
	private final SubscriptionMapper subscriptions;
	private final TenantMapper tenants;
	private final AuditService audit;
	private final Clock clock;

	SaasPaymentService(SaasPaymentMapper payments, SubscriptionMapper subscriptions, TenantMapper tenants, AuditService audit, Clock clock) {
		this.payments = payments;
		this.subscriptions = subscriptions;
		this.tenants = tenants;
		this.audit = audit;
		this.clock = clock;
	}

	/** {@code isNew} false: gửi lại cùng Idempotency-Key, trả bản ghi cũ, không ghi thêm. */
	public record Recorded(PaymentItem payment, boolean isNew) {
	}

	@Transactional(transactionManager = "platformTransactionManager", readOnly = true)
	public Preview preview(UUID tenantId, String planCode, int months) {
		requirePayableTenant(tenantId);
		Plan plan = requirePayablePlan(planCode);
		if (months < 1 || months > 36) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "Số tháng phải từ 1 đến 36.");
		}
		LocalDate today = today();
		Subscription live = subscriptions.findLive(tenantId).orElse(null);
		boolean running = live != null && (live.endsOn == null || !live.endsOn.isBefore(today));
		return new Preview(live == null ? null : live.planName, live == null ? "NONE" : running ? live.status : "EXPIRED",
				live == null ? null : live.endsOn, newEnd(live, planCode, months, today),
				plan.monthlyPrice.multiply(BigDecimal.valueOf(months)).toPlainString(),
				!running || live.planCode.equals(planCode));
	}

	@Transactional(transactionManager = "platformTransactionManager")
	public Recorded record(UUID tenantId, String idempotencyKey, SaasPaymentRequests.Record request) {
		if (idempotencyKey == null || !IDEMPOTENCY_KEY.matcher(idempotencyKey).matches()) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "Header Idempotency-Key bắt buộc, 8-100 ký tự gồm chữ, số, '_', '.', ':' hoặc '-'.");
		}
		payments.lockTenant(tenantId);
		SaasPayment existing = payments.findByIdempotencyKey(idempotencyKey).orElse(null);
		if (existing != null) {
			if (!existing.tenantId.equals(tenantId) || !existing.planCode.equals(request.planCode()) || existing.months != request.months()
					|| existing.amount.compareTo(request.amount()) != 0 || !Objects.equals(existing.method, request.method())) {
				throw new ApiException(ErrorCode.IDEMPOTENCY_KEY_REUSED, "Idempotency-Key này đã được dùng cho một khoản thu khác.");
			}
			return new Recorded(item(existing), false);
		}
		requirePayableTenant(tenantId);
		requirePayablePlan(request.planCode());
		LocalDate today = today();
		LocalDate receivedOn = request.receivedOn() == null ? today : request.receivedOn();
		if (receivedOn.isAfter(today) || receivedOn.isBefore(today.minusDays(MAX_BACKDATE_DAYS))) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "Ngày nhận tiền không được ở tương lai hoặc cũ hơn một năm.");
		}

		SaasPayment payment = new SaasPayment();
		Subscription live = subscriptions.lockLive(tenantId).orElse(null);
		LocalDate endsOn = newEnd(live, request.planCode(), request.months(), today);
		if (live != null) {
			subscriptions.closeLive(live.id, "ENDED");
			payment.previousSubscriptionId = live.id;
			payment.previousStatus = live.status;
		}
		payment.subscriptionId = subscriptions.insert(tenantId, request.planCode(), "ACTIVE", today, endsOn, "Gia hạn theo khoản thu", currentActor());
		payment.tenantId = tenantId;
		payment.planCode = request.planCode();
		payment.months = request.months();
		payment.amount = request.amount();
		payment.method = request.method();
		payment.receivedOn = receivedOn;
		payment.note = request.note() == null || request.note().isBlank() ? null : request.note().strip();
		UUID id = payments.insert(payment, idempotencyKey, currentActor());
		audit.record(AuditAction.SAAS_PAYMENT_RECORDED, id, tenantId, null,
				request.planCode() + ":" + request.months() + ":" + request.amount().toPlainString() + ":" + request.method() + ":" + endsOn, null);
		return new Recorded(item(require(id)), true);
	}

	@Transactional(transactionManager = "platformTransactionManager")
	public VoidResult voidPayment(UUID id, SaasPaymentRequests.VoidReason reason) {
		payments.lockTenant(require(id).tenantId);
		SaasPayment payment = require(id);
		if (!"RECORDED".equals(payment.status)) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Khoản thu này đã được hủy.");
		}
		if (payments.existsRecordedAfter(payment.subscriptionId)) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Trung tâm có khoản thu mới hơn được cộng nối tiếp vào khoản này. Hãy hủy khoản mới nhất trước.");
		}
		boolean restored = subscriptions.lockLive(payment.tenantId).filter(live -> live.id.equals(payment.subscriptionId)).map(live -> {
			subscriptions.closeLive(live.id, "CANCELLED");
			if (payment.previousSubscriptionId != null) {
				payments.reopenSubscription(payment.previousSubscriptionId, payment.previousStatus);
			}
			return true;
		}).orElse(false);
		payments.markVoided(id, reason.name(), currentActor());
		audit.record(AuditAction.SAAS_PAYMENT_VOIDED, id, payment.tenantId, "RECORDED:" + payment.amount.toPlainString(),
				"VOIDED:" + reason.name() + (restored ? ":RESTORED" : ":UNCHANGED"), null);
		return new VoidResult(item(require(id)), restored);
	}

	@Transactional(transactionManager = "platformTransactionManager", readOnly = true)
	public PaymentPage list(UUID tenantId, String month, int page, int size) {
		if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "Tham số phân trang không hợp lệ: page >= 0 và 1 <= size <= " + MAX_PAGE_SIZE + ".");
		}
		LocalDate from = null;
		LocalDate to = null;
		if (month != null && !month.isBlank()) {
			try {
				YearMonth parsed = YearMonth.parse(month);
				from = parsed.atDay(1);
				to = parsed.plusMonths(1).atDay(1);
			}
			catch (DateTimeParseException invalid) {
				throw new ApiException(ErrorCode.VALIDATION_FAILED, "Tháng phải có dạng yyyy-MM.");
			}
		}
		return new PaymentPage(payments.list(tenantId, from, to, size, (long) page * size).stream().map(SaasPaymentService::item).toList(),
				page, size, payments.count(tenantId, from, to), payments.total(tenantId, from, to).toPlainString());
	}

	/** Cùng gói còn hạn thì nối tiếp; khác gói, đã hết hạn, chưa có hoặc không thời hạn thì tính từ hôm nay. */
	private static LocalDate newEnd(Subscription live, String planCode, int months, LocalDate today) {
		LocalDate base = today.minusDays(1);
		if (live != null && live.planCode.equals(planCode) && live.endsOn != null && live.endsOn.isAfter(base)) {
			base = live.endsOn;
		}
		return base.plusMonths(months);
	}

	private Tenant requirePayableTenant(UUID tenantId) {
		Tenant tenant = tenants.findById(tenantId).orElseThrow(() -> new ApiException(ErrorCode.TENANT_NOT_FOUND, "Không tìm thấy tổ chức."));
		if (tenant.getStatus() == TenantStatus.ARCHIVED) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Tổ chức đã lưu trữ, không ghi thu được.");
		}
		return tenant;
	}

	private Plan requirePayablePlan(String planCode) {
		Plan plan = subscriptions.findPlan(planCode)
				.orElseThrow(() -> new ApiException(ErrorCode.VALIDATION_FAILED, "Gói dịch vụ không tồn tại: " + planCode));
		if (SubscriptionService.FREE.equals(plan.code)) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "Gói miễn phí không thu tiền.");
		}
		return plan;
	}

	private SaasPayment require(UUID id) {
		return payments.findById(id).orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy khoản thu."));
	}

	private LocalDate today() {
		return LocalDate.now(clock.withZone(SubscriptionService.ZONE));
	}

	private static PaymentItem item(SaasPayment p) {
		return new PaymentItem(p.id, p.tenantId, p.tenantName, p.planName, p.months, p.amount.toPlainString(), p.method, p.receivedOn, p.note,
				p.subscriptionEndsOn, p.status, p.voidReason, p.voidedAt, p.recordedByName, p.recordedAt);
	}

	private static UUID currentActor() {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		return authentication != null && authentication.getPrincipal() instanceof AuthenticatedUser user ? user.userId() : null;
	}

}
