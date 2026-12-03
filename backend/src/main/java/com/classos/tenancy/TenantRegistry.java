package com.classos.tenancy;

import java.util.UUID;

import com.classos.common.error.ApiException;
import com.classos.common.error.ErrorCode;
import com.classos.tenancy.registry.Tenant;
import com.classos.tenancy.registry.TenantMapper;
import com.classos.tenancy.registry.TenantStatus;

/**
 * Tra tenant từ registry {@code platform.tenants} cho mỗi transaction tenant (không cache), nên tạm khóa hay lưu trữ
 * có hiệu lực ngay ở transaction kế tiếp. Chỉ tenant ACTIVE mới có context.
 */
public class TenantRegistry {

	private final TenantMapper tenantMapper;

	public TenantRegistry(TenantMapper tenantMapper) {
		this.tenantMapper = tenantMapper;
	}

	public TenantContext resolveActive(UUID tenantId) {
		if (tenantId == null) {
			throw new TenantContextException("Thiếu tenantId.");
		}
		Tenant tenant = tenantMapper.findById(tenantId)
				.orElseThrow(() -> new ApiException(ErrorCode.TENANT_NOT_FOUND, "Không tìm thấy tổ chức."));
		if (tenant.getStatus() != TenantStatus.ACTIVE) {
			throw new ApiException(ErrorCode.TENANT_UNAVAILABLE, "Tổ chức hiện không hoạt động.");
		}
		return new TenantContext(tenant.getId(), tenant.getSchemaName());
	}

}
