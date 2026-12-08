package com.classos.platform.provisioning;

import java.time.OffsetDateTime;
import java.util.UUID;

/** Một dòng {@code platform.tenant_schema_states}; MyBatis điền thẳng vào các trường. */
public class TenantSchemaState {

	public UUID tenantId;
	public String version;
	public ProvisionErrorCode errorCode;
	public OffsetDateTime checkedAt;

}
