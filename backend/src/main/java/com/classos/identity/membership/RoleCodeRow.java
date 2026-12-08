package com.classos.identity.membership;

/** Một cặp (vai có sẵn, quyền); {@code granted} chỉ có nghĩa với chỗ trung tâm đã đổi (MyBatis nạp qua setter). */
public class RoleCodeRow {

	private String roleCode;
	private String permissionCode;
	private boolean granted;

	public String getRoleCode() {
		return roleCode;
	}

	public void setRoleCode(String roleCode) {
		this.roleCode = roleCode;
	}

	public String getPermissionCode() {
		return permissionCode;
	}

	public void setPermissionCode(String permissionCode) {
		this.permissionCode = permissionCode;
	}

	public boolean isGranted() {
		return granted;
	}

	public void setGranted(boolean granted) {
		this.granted = granted;
	}

}
