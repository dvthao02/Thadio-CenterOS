package com.classos.platform.membership;

import java.util.UUID;

import com.classos.tenancy.registry.TenantStatus;

/** Một membership ACTIVE cùng trạng thái của tenant tương ứng. */
public class TenantAccessRow {

	private UUID membershipId;
	private TenantStatus tenantStatus;

	public UUID getMembershipId() {
		return membershipId;
	}

	public void setMembershipId(UUID membershipId) {
		this.membershipId = membershipId;
	}

	public TenantStatus getTenantStatus() {
		return tenantStatus;
	}

	public void setTenantStatus(TenantStatus tenantStatus) {
		this.tenantStatus = tenantStatus;
	}

}
