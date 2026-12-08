package com.classos.identity.membership;

/** Role của một membership kèm phạm vi dữ liệu của role và role đó có cấp quyền đang kiểm hay không. */
public class RoleScopeRow {

	private String roleCode;
	private String dataScope;
	private boolean isGranting;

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

	public boolean isGranting() {
		return isGranting;
	}

	public void setGranting(boolean isGranting) {
		this.isGranting = isGranting;
	}

}
