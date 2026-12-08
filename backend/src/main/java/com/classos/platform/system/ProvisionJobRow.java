package com.classos.platform.system;

import java.time.OffsetDateTime;
import java.util.UUID;

/** Lần tạo database gần nhất của một tổ chức; MyBatis điền thẳng vào các trường. */
public class ProvisionJobRow {

	public UUID tenantId;
	public String tenantName;
	public String slug;
	public String tenantStatus;
	public String status;
	public int attempts;
	public String errorCode;
	public OffsetDateTime createdAt;
	public OffsetDateTime finishedAt;

}
