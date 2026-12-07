package com.classos.platform.subscription;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

/** Dòng `platform.subscriptions` kèm tên gói; MyBatis điền thẳng vào các trường. */
public class Subscription {

	public UUID id;
	public UUID tenantId;
	public String planCode;
	public String planName;
	public Integer studentLimit;
	public String status;
	public LocalDate startedOn;
	public LocalDate endsOn;
	public String note;
	public UUID createdBy;
	public OffsetDateTime createdAt;

}
