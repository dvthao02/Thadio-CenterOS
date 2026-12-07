package com.classos.tenancy;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Gói dịch vụ đang áp dụng cho một tổ chức. Giao diện nằm ở tầng nền để module nghiệp vụ (management) hỏi hạn mức mà không phụ thuộc vùng platform;
 * hiện thực nằm ở platform.subscription.
 */
public interface TenantPlan {

	/**
	 * @param state TRIAL (đang dùng thử), ACTIVE (đã kích hoạt), EXPIRED (thuê bao quá ngày hết hạn nên về gói miễn phí), NONE (không có thuê bao đang hoạt động: chưa từng có hoặc đã ngừng; gói miễn phí)
	 * @param studentLimit số học viên ACTIVE tối đa; null = không giới hạn
	 * @param endsOn ngày cuối còn hiệu lực của thuê bao (null nếu không hết hạn hoặc không có)
	 */
	record Snapshot(String planCode, String planName, String state, LocalDate endsOn, Integer studentLimit) {
	}

	Snapshot current(UUID tenantId);

}
