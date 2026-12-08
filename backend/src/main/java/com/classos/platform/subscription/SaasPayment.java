package com.classos.platform.subscription;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

/** Dòng `platform.saas_payments` kèm tên trung tâm, tên gói và người ghi; MyBatis điền thẳng vào các trường. */
public class SaasPayment {

	public UUID id;
	public UUID tenantId;
	public String tenantName;
	public String planCode;
	public String planName;
	public int months;
	public BigDecimal amount;
	/** Giá niêm yết lúc ghi thu; null với khoản ghi trước khi có cột này. */
	public BigDecimal listAmount;
	public String method;
	public LocalDate receivedOn;
	public String note;
	public UUID subscriptionId;
	public LocalDate subscriptionEndsOn;
	public UUID previousSubscriptionId;
	public String previousStatus;
	public String status;
	public String voidReason;
	public OffsetDateTime voidedAt;
	public String recordedByName;
	public OffsetDateTime recordedAt;

}
