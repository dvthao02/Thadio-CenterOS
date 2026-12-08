package com.classos.platform.system;

import java.time.OffsetDateTime;
import java.util.UUID;

/** Phiên bản database của một tổ chức; MyBatis điền thẳng vào các trường. Không có tên schema. */
public class SchemaRow {

	public UUID tenantId;
	public String tenantName;
	public String slug;
	public String tenantStatus;
	public String version;
	public String errorCode;
	public OffsetDateTime checkedAt;
	/** CURRENT, MISMATCH, ERROR hoặc UNKNOWN. */
	public String state;

}
