package com.classos.platform.membership;

/** Role của một membership kèm phạm vi dữ liệu mặc định của role. */
public class RoleScopeRow {

	private String roleCode;
	private String dataScope;

	public String getRoleCode() {
		return roleCode;
	}

	public void setRoleCode(String roleCode) {
		this.roleCode = roleCode;
	}

	public String getDataScope() {
		return dataScope;
	}

	public void setDataScope(String dataScope) {
		this.dataScope = dataScope;
	}

}
