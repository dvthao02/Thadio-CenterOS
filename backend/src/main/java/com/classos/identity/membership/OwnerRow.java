package com.classos.identity.membership;

import java.util.UUID;

/** Chủ đang hoạt động của một tổ chức: id, tên hiển thị và đã từng đăng nhập chưa. Không có email, số điện thoại. */
public class OwnerRow {

	private UUID userId;
	private String displayName;
	private boolean hasSignedIn;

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

	public boolean isHasSignedIn() {
		return hasSignedIn;
	}

	public void setHasSignedIn(boolean hasSignedIn) {
		this.hasSignedIn = hasSignedIn;
	}

}
