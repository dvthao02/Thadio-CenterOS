package com.classos.tenancy;

import java.util.UUID;

/**
 * Tenant mà một transaction tenant đang làm việc. Chỉ tạo từ registry ({@code platform.tenants}) sau khi kiểm tra tenant
 * ACTIVE, không bao giờ từ dữ liệu client. Tên schema được kiểm tra định dạng ngay khi tạo.
 */
public record TenantContext(UUID tenantId, String schemaName) {

	public TenantContext {
		if (tenantId == null) {
			throw new IllegalArgumentException("Thiếu tenantId.");
		}
		if (!TenantSchemaName.isValid(schemaName)) {
			throw new IllegalArgumentException("Tên schema tenant không đúng định dạng.");
		}
	}

}
