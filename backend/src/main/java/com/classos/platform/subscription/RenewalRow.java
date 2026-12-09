package com.classos.platform.subscription;

import java.time.OffsetDateTime;

/** Một trung tâm có gói sắp hoặc đã hết hạn, kèm lần nhắc gần nhất của đúng kỳ hạn đó. */
public class RenewalRow extends SubscriptionOverviewRow {

	public OffsetDateTime lastRemindedAt;
	public String lastRemindedByName;

}
