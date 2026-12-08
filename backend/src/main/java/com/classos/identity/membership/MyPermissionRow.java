package com.classos.identity.membership;

import java.util.UUID;

/** Một quyền hiệu lực của người dùng trong một tổ chức (MyBatis nạp qua setter). */
public class MyPermissionRow {

	private UUID tenantId;
	private String permissionCode;

	public UUID getTenantId() {
		return tenantId;
	}

	public void setTenantId(UUID tenantId) {
		this.tenantId = tenantId;
	}

	public String getPermissionCode() {
		return permissionCode;
	}

	public void setPermissionCode(String permissionCode) {
		this.permissionCode = permissionCode;
	}

}
