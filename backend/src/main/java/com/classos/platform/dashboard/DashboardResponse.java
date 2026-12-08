package com.classos.platform.dashboard;

import java.util.List;

import com.classos.platform.subscription.SubscriptionResponses.SubscriptionOverviewItem;

/** Mỗi số khớp đúng danh sách tương ứng: cùng điều kiện lọc, chỉ đếm. {@code upcoming}: còn hiệu lực, hết sớm nhất trước. */
public record DashboardResponse(TenantCounts tenants, SubscriptionCounts subscriptions, List<SubscriptionOverviewItem> upcoming) {

	public record SubscriptionCounts(long trial, long active, long expiring, long expired, int expiringDays) {
	}

}
