package com.classos.identity.membership;

import java.util.UUID;

/** Một vai tự thêm đang gán cho một thành viên (MyBatis nạp qua setter). */
public class MemberCustomRoleRow {

	private UUID userId;
	private UUID roleId;
	private String name;
	private String dataScope;

	public UUID getUserId() {
		return userId;
	}

	public void setUserId(UUID userId) {
		this.userId = userId;
	}

	public UUID getRoleId() {
		return roleId;
	}

	public void setRoleId(UUID roleId) {
		this.roleId = roleId;
	}

	public String getName() {
		return name;
	}

	public void setName(String name) {
		this.name = name;
	}

	public String getDataScope() {
		return dataScope;
	}

	public void setDataScope(String dataScope) {
		this.dataScope = dataScope;
	}

}
