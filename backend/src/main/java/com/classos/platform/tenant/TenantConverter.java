package com.classos.platform.tenant;

import org.mapstruct.Mapper;

import com.classos.tenancy.registry.Tenant;
import com.classos.identity.membership.OwnerRow;
import com.classos.platform.provisioning.ProvisionJob;

/**
 * Chuyển {@link Tenant} và {@link OwnerRow} sang DTO (MapStruct). Chỉ có chiều entity → response: converter không
 * nhận dữ liệu từ request để gán quyền, tenant hay trường nhạy cảm (AGENTS.md §7).
 */
@Mapper
public interface TenantConverter {

	TenantResponse toResponse(Tenant tenant);

	TenantListItem toListItem(TenantListRow row);

	TenantDetailResponse.OwnerResponse toOwnerResponse(OwnerRow owner);

	TenantDetailResponse.ProvisioningResponse toProvisioningResponse(ProvisionJob job);

}
