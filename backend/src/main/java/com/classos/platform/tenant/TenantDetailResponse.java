package com.classos.platform.tenant;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import com.classos.tenancy.registry.Tenant;
import com.classos.tenancy.registry.TenantStatus;
import com.classos.platform.provisioning.ProvisionErrorCode;
import com.classos.platform.provisioning.ProvisionJobStatus;

/**
 * Chi tiết tổ chức cho quản trị platform: thông tin và liên hệ, các chủ đang hoạt động (không có email, số điện thoại)
 * và tình trạng tạo schema lần gần nhất ({@code provisioning}, rỗng nếu chưa từng có job). Không có tên schema.
 * {@code version} gửi lại khi sửa để không ghi đè thay đổi của người khác.
 */
public record TenantDetailResponse(
		UUID id,
		String slug,
		String name,
		TenantStatus status,
		OffsetDateTime createdAt,
		OffsetDateTime updatedAt,
		String contactName,
		String contactPhone,
		String contactEmail,
		long version,
		List<OwnerResponse> owners,
		ProvisioningResponse provisioning) {

	public record OwnerResponse(UUID userId, String displayName, boolean hasSignedIn) {
	}

	/** {@code errorCode} là mã cố định, không có thông điệp lỗi gốc. */
	public record ProvisioningResponse(ProvisionJobStatus status, int attempts, ProvisionErrorCode errorCode,
			OffsetDateTime updatedAt) {
	}

	static TenantDetailResponse of(Tenant tenant, List<OwnerResponse> owners, ProvisioningResponse provisioning) {
		return new TenantDetailResponse(tenant.getId(), tenant.getSlug(), tenant.getName(), tenant.getStatus(),
				tenant.getCreatedAt(), tenant.getUpdatedAt(), tenant.getContactName(), tenant.getContactPhone(),
				tenant.getContactEmail(), tenant.getVersion(), owners, provisioning);
	}

}
