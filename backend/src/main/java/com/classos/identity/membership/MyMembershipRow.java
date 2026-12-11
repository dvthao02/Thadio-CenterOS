package com.classos.identity.membership;

import java.util.UUID;

/** Một dòng (tổ chức, role) của người dùng hiện tại; nhiều role thì nhiều dòng. */
public class MyMembershipRow {

	private UUID tenantId;
	private String slug;
	private String tenantName;
	private String roleCode;

	public UUID getTenantId() {
		return tenantId;
	}

	public void setTenantId(UUID tenantId) {
		this.tenantId = tenantId;
	}

	public String getSlug() {
		return slug;
	}

	public void setSlug(String slug) {
		this.slug = slug;
	}

	public String getTenantName() {
		return tenantName;
	}

	public void setTenantName(String tenantName) {
		this.tenantName = tenantName;
	}

	private String customRoleName;

	public String getCustomRoleName() {
		return customRoleName;
	}

	public void setCustomRoleName(String customRoleName) {
		this.customRoleName = customRoleName;
	}

	public String getRoleCode() {
		return roleCode;
	}

	public void setRoleCode(String roleCode) {
		this.roleCode = roleCode;
	}

}
