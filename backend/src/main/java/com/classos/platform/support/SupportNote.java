package com.classos.platform.support;

import java.time.OffsetDateTime;
import java.util.UUID;

/** Dòng `platform.support_notes` kèm tên người ghi; MyBatis điền thẳng vào các trường. */
public class SupportNote {

	public UUID id;
	public String body;
	public String createdByName;
	public OffsetDateTime createdAt;

}
