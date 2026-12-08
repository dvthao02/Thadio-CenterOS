package com.classos.identity.account;

import java.util.UUID;

/** Phần cần dùng của một dòng {@code platform.password_links} còn đổi được mật khẩu. */
public class PasswordLink {

	private UUID id;
	private UUID userId;

	public UUID getId() {
		return id;
	}

	public void setId(UUID id) {
		this.id = id;
	}

	public UUID getUserId() {
		return userId;
	}

	public void setUserId(UUID userId) {
		this.userId = userId;
	}

}
