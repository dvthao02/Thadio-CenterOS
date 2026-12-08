package com.classos.identity.membership;

import java.util.UUID;

/** Một vai tự thêm của trung tâm (MyBatis nạp qua setter). */
public class TenantRoleRow {

	private UUID id;
	private String name;
	private String dataScope;
	private long version;
	private int memberCount;

	public UUID getId() {
		return id;
	}

	public void setId(UUID id) {
		this.id = id;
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
