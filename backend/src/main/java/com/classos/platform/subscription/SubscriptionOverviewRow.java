package com.classos.platform.subscription;

import java.time.LocalDate;
import java.util.UUID;

/** Một trung tâm kèm thuê bao đang sống (nếu có) và người cần gọi; MyBatis điền thẳng vào các trường. */
public class SubscriptionOverviewRow {

	public UUID tenantId;
	public String tenantName;
	public String slug;
	public String tenantStatus;
	public String planCode;
	public String planName;
	public String state;
	public LocalDate endsOn;
	public String contactName;
	public String contactPhone;

}
