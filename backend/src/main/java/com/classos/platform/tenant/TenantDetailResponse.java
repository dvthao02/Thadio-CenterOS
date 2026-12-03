package com.classos.platform.tenant;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import com.classos.tenancy.registry.TenantStatus;
import com.classos.platform.provisioning.ProvisionErrorCode;
import com.classos.platform.provisioning.ProvisionJobStatus;

/**
 * Chi tiết tổ chức cho quản trị platform: thông tin tổ chức, các chủ đang hoạt động (chỉ id và tên hiển thị) và
 * tình trạng tạo schema lần gần nhất ({@code provisioning}, rỗng nếu chưa từng có job). Không có tên schema.
 */
public record TenantDetailResponse(
		UUID id,
		String slug,
		String name,
		TenantStatus status,
		OffsetDateTime createdAt,
		OffsetDateTime updatedAt,
		List<OwnerResponse> owners,
		ProvisioningResponse provisioning) {

	public record OwnerResponse(UUID userId, String displayName) {
	}

	/** {@code errorCode} là mã cố định, không có thông điệp lỗi gốc. */
	public record ProvisioningResponse(ProvisionJobStatus status, int attempts, ProvisionErrorCode errorCode,
			OffsetDateTime updatedAt) {
	}

	static TenantDetailResponse of(TenantResponse tenant, List<OwnerResponse> owners, ProvisioningResponse provisioning) {
		return new TenantDetailResponse(tenant.id(), tenant.slug(), tenant.name(), tenant.status(),
				tenant.createdAt(), tenant.updatedAt(), owners, provisioning);
	}

}
