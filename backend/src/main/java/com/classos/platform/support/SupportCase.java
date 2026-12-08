package com.classos.platform.support;

import java.time.OffsetDateTime;
import java.util.UUID;

/** Dòng `platform.support_cases` kèm tên trung tâm và người tạo; MyBatis điền thẳng vào các trường. */
public class SupportCase {

	public UUID id;
	public UUID tenantId;
	public String tenantName;
	public String title;
	public String status;
	public String createdByName;
	public OffsetDateTime createdAt;
	public OffsetDateTime updatedAt;
	public int version;

}
