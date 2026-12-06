package com.classos.identity.membership;

import java.util.UUID;

/** Một dòng thành viên của tổ chức (membership + tài khoản); {@code roles} là danh sách mã role nối bằng dấu phẩy. Lớp có setter vì MyBatis nạp qua setter. */
public class MemberRow {

	private UUID userId;
	private String displayName;
	private String email;
	private String phone;
	private MembershipStatus status;
	private String roles;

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

	public String getEmail() {
		return email;
	}

	public void setEmail(String email) {
		this.email = email;
	}

	public String getPhone() {
		return phone;
	}

	public void setPhone(String phone) {
		this.phone = phone;
	}

	public MembershipStatus getStatus() {
		return status;
	}

	public void setStatus(MembershipStatus status) {
		this.status = status;
	}

	public String getRoles() {
		return roles;
	}

	public void setRoles(String roles) {
		this.roles = roles;
	}

}
