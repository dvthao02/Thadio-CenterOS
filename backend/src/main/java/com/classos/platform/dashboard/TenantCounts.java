package com.classos.platform.dashboard;

/** Số trung tâm theo trạng thái; MyBatis điền thẳng vào các trường. */
public class TenantCounts {

	public long active;
	public long provisioning;
	public long failed;
	public long suspended;
	/** Tạo trong 30 ngày qua, không tính đã lưu trữ. */
	public long createdLast30Days;

}
