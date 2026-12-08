package com.classos.platform.account;

import java.util.UUID;

/** Tư cách thành viên của một tài khoản; {@code roles} là danh sách mã vai trò ngăn bởi dấu phẩy. */
public class AccountMembershipRow {

	private UUID tenantId;
	private String tenantName;
	private String slug;
	private String status;
	private String roles;

	public UUID getTenantId() {
		return tenantId;
	}

	public void setTenantId(UUID tenantId) {
		this.tenantId = tenantId;
	}

	public String getTenantName() {
		return tenantName;
	}

	public void setTenantName(String tenantName) {
		this.tenantName = tenantName;
	}

	public String getSlug() {
		return slug;
	}

	public void setSlug(String slug) {
		this.slug = slug;
	}

	public String getStatus() {
		return status;
	}

	public void setStatus(String status) {
		this.status = status;
	}

	public String getRoles() {
		return roles;
	}

	public void setRoles(String roles) {
		this.roles = roles;
	}

}
