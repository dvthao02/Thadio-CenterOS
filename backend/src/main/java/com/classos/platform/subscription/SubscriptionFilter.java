package com.classos.platform.subscription;

/** Bộ lọc màn "Đăng ký gói". {@code EXPIRING} chồng lên dùng thử và đang hoạt động: còn hiệu lực nhưng sắp hết. */
public enum SubscriptionFilter {
	TRIAL,
	ACTIVE,
	EXPIRING,
	EXPIRED,
	NONE
}
