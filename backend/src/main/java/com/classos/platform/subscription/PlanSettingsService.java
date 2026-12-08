package com.classos.platform.subscription;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.classos.audit.AuditAction;
import com.classos.audit.AuditService;
import com.classos.common.error.ApiException;
import com.classos.common.error.ErrorCode;
import com.classos.platform.subscription.SubscriptionResponses.PlanResponse;
import com.classos.platform.subscription.SubscriptionResponses.SettingsResponse;

/** Sửa giá, hạn mức gói và cấu hình dùng thử. Mọi thay đổi có audit giá trị cũ và mới. */
@Service
@Profile("!migrate-platform")
public class PlanSettingsService {

	private final SubscriptionMapper mapper;
	private final AuditService audit;

	PlanSettingsService(SubscriptionMapper mapper, AuditService audit) {
		this.mapper = mapper;
		this.audit = audit;
	}

	@Transactional(transactionManager = "platformTransactionManager", readOnly = true)
	public SettingsResponse settings() {
		return response(mapper.findSettings());
	}

	@Transactional(transactionManager = "platformTransactionManager")
	public PlanResponse updatePlan(String code, PlanSettingsRequests.UpdatePlan request) {
		Plan before = mapper.findPlan(code).orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy gói dịch vụ."));
		if (SubscriptionService.FREE.equals(code) && request.monthlyPrice().signum() != 0) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "Gói miễn phí phải có giá 0 đồng.");
		}
		String name = request.name() == null || request.name().isBlank() ? before.name : request.name().strip();
		boolean isActive = request.isActive() == null ? before.isActive : request.isActive();
		if (!isActive && SubscriptionService.FREE.equals(code)) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "Gói miễn phí là mức mặc định khi hết hạn, không ngừng được.");
		}
		if (!isActive && code.equals(mapper.findSettings().trialPlanCode)) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "Gói này đang dùng làm gói dùng thử. Hãy đổi gói dùng thử trong Cài đặt trước.");
		}
		if (mapper.updatePlan(code, name, request.studentLimit(), request.monthlyPrice(), isActive, request.version()) == 0) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Gói vừa được sửa ở nơi khác. Hãy tải lại rồi sửa tiếp.");
		}
		Plan after = mapper.findPlan(code).orElseThrow();
		audit.record(AuditAction.PLAN_UPDATED, auditId("plan:" + code), null, describe(before),
				describe(after) + (after.name.equals(before.name) ? "" : ":renamed"), null);
		return SubscriptionService.planResponse(after);
	}

	@Transactional(transactionManager = "platformTransactionManager")
	public PlanResponse createPlan(PlanSettingsRequests.CreatePlan request) {
		if (mapper.findPlan(request.code()).isPresent()) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Đã có gói mang mã " + request.code() + ".");
		}
		mapper.insertPlan(request.code(), request.name().strip(), request.studentLimit(), request.monthlyPrice());
		Plan created = mapper.findPlan(request.code()).orElseThrow();
		audit.record(AuditAction.PLAN_CREATED, auditId("plan:" + created.code), null, null, describe(created), null);
		return SubscriptionService.planResponse(created);
	}

	@Transactional(transactionManager = "platformTransactionManager")
	public SettingsResponse updateSettings(PlanSettingsRequests.UpdateSettings request) {
		BillingSettings before = mapper.findSettings();
		if (SubscriptionService.FREE.equals(request.trialPlanCode()) || !mapper.findPlan(request.trialPlanCode()).map(plan -> plan.isActive).orElse(false)) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "Gói dùng thử phải là một gói có thu phí và đang bán.");
		}
		if (mapper.updateSettings(request.trialDays(), request.trialPlanCode(), request.expiringDays(), request.version()) == 0) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Cài đặt vừa được sửa ở nơi khác. Hãy tải lại rồi sửa tiếp.");
		}
		BillingSettings after = mapper.findSettings();
		audit.record(AuditAction.BILLING_SETTINGS_UPDATED, auditId("billing-settings"), null, describe(before), describe(after), null);
		return response(after);
	}

	@Transactional(transactionManager = "platformTransactionManager")
	public SettingsResponse updateBankAccount(PlanSettingsRequests.UpdateBankAccount request) {
		BillingSettings before = mapper.findSettings();
		String bankName = request.bankName() == null || request.bankName().isBlank() ? null : request.bankName().strip();
		if (mapper.updateBankAccount(request.bankBin(), bankName, request.accountNumber(), request.accountName().strip(), request.version()) == 0) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Cài đặt vừa được sửa ở nơi khác. Hãy tải lại rồi sửa tiếp.");
		}
		BillingSettings after = mapper.findSettings();
		audit.record(AuditAction.BILLING_SETTINGS_UPDATED, auditId("billing-settings"), null, describeBank(before), describeBank(after), null);
		return response(after);
	}

	/** Nhật ký chỉ giữ ngân hàng và bốn số cuối. */
	private static String describeBank(BillingSettings settings) {
		return settings.bankAccount == null ? "bank=none"
				: "bank=" + settings.bankBin + ":****" + settings.bankAccount.substring(settings.bankAccount.length() - 4);
	}

	/** Nhật ký cần mã đối tượng kiểu UUID; gói và cài đặt không có nên dùng mã cố định suy ra từ tên. */
	private static UUID auditId(String name) {
		return UUID.nameUUIDFromBytes(name.getBytes(StandardCharsets.UTF_8));
	}

	private static String describe(Plan plan) {
		return plan.code + ":" + (plan.studentLimit == null ? "no-limit" : plan.studentLimit) + ":" + plan.monthlyPrice.toPlainString()
				+ (plan.isActive ? "" : ":stopped");
	}

	private static String describe(BillingSettings settings) {
		return "trial=" + settings.trialDays + ":" + settings.trialPlanCode + ":expiring=" + settings.expiringDays;
	}

	private static SettingsResponse response(BillingSettings settings) {
		return new SettingsResponse(settings.trialDays, settings.trialPlanCode, settings.expiringDays, settings.version, settings.bankBin,
				settings.bankName, settings.bankAccount, settings.bankAccountName);
	}

}
