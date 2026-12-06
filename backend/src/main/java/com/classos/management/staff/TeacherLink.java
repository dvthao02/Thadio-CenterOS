package com.classos.management.staff;

import java.util.UUID;

/** Hồ sơ giáo viên và tài khoản đang gắn (nếu có). Lớp có setter vì MyBatis nạp qua setter. */
public class TeacherLink {

	private UUID id;
	private UUID userId;
	private String fullName;
	private String status;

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

	public String getFullName() {
		return fullName;
	}

	public void setFullName(String fullName) {
		this.fullName = fullName;
	}

	public String getStatus() {
		return status;
	}

	public void setStatus(String status) {
		this.status = status;
	}

}
