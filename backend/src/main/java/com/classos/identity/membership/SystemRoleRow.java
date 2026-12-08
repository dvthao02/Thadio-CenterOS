package com.classos.identity.membership;

/** Phiên bản và số thành viên của một vai có sẵn trong trung tâm (MyBatis nạp qua setter). */
public class SystemRoleRow {

	private String roleCode;
	private String dataScope;
	private long version;
	private int memberCount;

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

	public long getVersion() {
		return version;
	}

	public void setVersion(long version) {
		this.version = version;
	}

	public int getMemberCount() {
		return memberCount;
	}

	public void setMemberCount(int memberCount) {
		this.memberCount = memberCount;
	}

}
