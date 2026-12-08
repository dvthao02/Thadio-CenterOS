package com.classos.platform.subscription;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.classos.tenancy.TenantPlan;

public final class SubscriptionResponses {

	private SubscriptionResponses() {
	}

	/** {@code monthlyPrice} là chuỗi số nguyên đồng; {@code studentLimit} null = không giới hạn. Giá chỉ để hiển thị. */
	public record PlanResponse(String code, String name, Integer studentLimit, String monthlyPrice, int version, boolean isActive) {
	}

	public record SettingsResponse(int trialDays, String trialPlanCode, int expiringDays, int version, String bankBin, String bankName,
			String bankAccount, String bankAccountName) {
	}

	/** {@code qrSvg} null khi chưa khai tài khoản nhận tiền. */
	public record FeeReminder(UUID tenantId, String tenantName, String planCode, String planName, int months, String amount, String state,
			LocalDate endsOn, String contactName, String contactPhone, String message, String qrSvg) {
	}

	public record RevenueByMonth(String month, String amount, long payments) {
	}

	public record RevenueByPlan(String planCode, String planName, String amount, long payments) {
	}

	public record Revenue(String totalAmount, long payments, List<RevenueByMonth> months, List<RevenueByPlan> plans) {
	}

	public record SubscriptionItem(UUID id, String planCode, String planName, String status, LocalDate startedOn, LocalDate endsOn, String note) {
	}

	/** {@code state}: TRIAL, ACTIVE, EXPIRED hoặc NONE. {@code daysLeft} tính cả hôm nay; null khi không có ngày hết hạn hoặc đã hết. */
	public record SubscriptionOverviewItem(UUID tenantId, String tenantName, String slug, String tenantStatus, String planCode, String planName,
			String state,
			LocalDate endsOn, Long daysLeft, String contactName, String contactPhone) {
	}

	/** {@code subscription} là thuê bao đang sống (null nếu chưa có hoặc đã ngừng); {@code effective} là gói thực tế đang áp dụng. */
	public record SubscriptionView(UUID tenantId, SubscriptionItem subscription, TenantPlan.Snapshot effective, List<SubscriptionItem> history) {
	}

}
