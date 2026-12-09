package com.classos.platform.tenant;

import java.time.OffsetDateTime;
import java.util.UUID;

/** MyBatis điền thẳng vào các trường. */
class RegistrationRequestRow {

	UUID id;
	String centerName;
	String contactName;
	String phone;
	String email;
	String note;
	String status;
	String reason;
	UUID tenantId;
	OffsetDateTime createdAt;
	OffsetDateTime decidedAt;
	String decidedByName;
	String existingAccountName;

}
