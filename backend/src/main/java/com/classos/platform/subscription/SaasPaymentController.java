package com.classos.platform.subscription;

import java.util.UUID;

import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.classos.identity.access.Permission;
import com.classos.platform.subscription.SaasPaymentResponses.PaymentItem;
import com.classos.platform.subscription.SaasPaymentResponses.PaymentPage;
import com.classos.platform.subscription.SaasPaymentResponses.Preview;
import com.classos.platform.subscription.SaasPaymentResponses.VoidResult;
import com.classos.security.RequirePlatformPermission;

import jakarta.validation.Valid;

/** Thanh toán thuê bao ClassOS: chỉ PLATFORM_ADMIN có {@code platform.billing.manage}. Không liên quan học phí của trung tâm (BR-012). */
@RestController
@RequestMapping("/api/v1/platform")
@Profile("!migrate-platform")
public class SaasPaymentController {

	private final SaasPaymentService service;
	private final FeeReminderService reminders;
	private final RevenueService revenue;
	private final RenewalService renewals;

	SaasPaymentController(SaasPaymentService service, FeeReminderService reminders, RevenueService revenue, RenewalService renewals) {
		this.service = service;
		this.reminders = reminders;
		this.revenue = revenue;
		this.renewals = renewals;
	}

	@GetMapping("/tenants/{id}/fee-reminder")
	@RequirePlatformPermission(Permission.PLATFORM_BILLING_READ)
	public SubscriptionResponses.FeeReminder reminder(@PathVariable("id") UUID id,
			@RequestParam(name = "planCode", required = false) String planCode,
			@RequestParam(name = "months", defaultValue = "1") int months) {
		return reminders.compose(id, planCode, months);
	}

	@GetMapping("/renewals")
	@RequirePlatformPermission(Permission.PLATFORM_BILLING_READ)
	public SubscriptionResponses.Renewals renewals(@RequestParam(name = "months", defaultValue = "1") int months) {
		return renewals.list(months);
	}

	/** Người vận hành tự gửi tin; đây chỉ là dấu đã nhắc cho kỳ hạn hiện tại. */
	@PostMapping("/tenants/{id}/fee-reminder/sent")
	@RequirePlatformPermission(Permission.PLATFORM_BILLING_RECORD)
	public ResponseEntity<Void> reminded(@PathVariable("id") UUID id) {
		renewals.markReminded(id);
		return ResponseEntity.noContent().build();
	}

	@GetMapping("/revenue")
	@RequirePlatformPermission(Permission.PLATFORM_BILLING_READ)
	public SubscriptionResponses.Revenue revenue(@RequestParam(name = "months", defaultValue = "12") int months) {
		return revenue.report(months);
	}

	@GetMapping("/payments")
	@RequirePlatformPermission(Permission.PLATFORM_BILLING_READ)
	public PaymentPage list(@RequestParam(name = "tenantId", required = false) UUID tenantId,
			@RequestParam(name = "month", required = false) String month,
			@RequestParam(name = "page", defaultValue = "0") int page,
			@RequestParam(name = "size", defaultValue = "20") int size) {
		return service.list(tenantId, month, page, size);
	}

	@GetMapping("/payments.csv")
	@RequirePlatformPermission(Permission.PLATFORM_BILLING_READ)
	public ResponseEntity<byte[]> export(@RequestParam(name = "tenantId", required = false) UUID tenantId,
			@RequestParam(name = "month", required = false) String month) {
		return service.export(tenantId, month).toResponse();
	}

	/** Một khoản thu, để in phiếu. */
	@GetMapping("/payments/{id}")
	@RequirePlatformPermission(Permission.PLATFORM_BILLING_READ)
	public PaymentItem get(@PathVariable("id") UUID id) {
		return service.get(id);
	}

	@GetMapping("/tenants/{id}/payments/preview")
	@RequirePlatformPermission(Permission.PLATFORM_BILLING_RECORD)
	public Preview preview(@PathVariable("id") UUID id, @RequestParam("planCode") String planCode, @RequestParam("months") int months,
			@RequestParam(name = "discountPercent", defaultValue = "0") int discountPercent) {
		return service.preview(id, planCode, months, discountPercent);
	}

	/** 201 khi ghi mới, 200 khi gửi lại cùng Idempotency-Key. */
	@PostMapping("/tenants/{id}/payments")
	@RequirePlatformPermission(Permission.PLATFORM_BILLING_RECORD)
	public ResponseEntity<PaymentItem> record(@PathVariable("id") UUID id,
			@RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey,
			@Valid @RequestBody SaasPaymentRequests.Record request) {
		SaasPaymentService.Recorded result = service.record(id, idempotencyKey, request);
		return ResponseEntity.status(result.isNew() ? HttpStatus.CREATED : HttpStatus.OK).body(result.payment());
	}

	@PostMapping("/payments/{id}/void")
	@RequirePlatformPermission(Permission.PLATFORM_BILLING_VOID)
	public VoidResult voidPayment(@PathVariable("id") UUID id, @Valid @RequestBody SaasPaymentRequests.Void request) {
		return service.voidPayment(id, request.reason());
	}

}
