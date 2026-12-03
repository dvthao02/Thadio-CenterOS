package com.classos.platform.membership;

import java.util.UUID;

/** Chủ đang hoạt động của một tổ chức (chỉ id và tên hiển thị). */
public class OwnerRow {

	private UUID userId;
	private String displayName;

	public UUID getUserId() {
		return userId;
	}

	public void setUserId(UUID userId) {
		this.userId = userId;
	}

	public String getDisplayName() {
		return displayName;
	}

	public void setDisplayName(String displayName) {
		this.displayName = displayName;
	}

}
