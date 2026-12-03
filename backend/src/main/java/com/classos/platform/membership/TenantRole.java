package com.classos.platform.membership;

/** Role trong một tenant (khớp bảng {@code platform.roles} có scope TENANT). PLATFORM_ADMIN không nằm ở đây. */
public enum TenantRole {
	OWNER,
	MANAGER,
	TEACHER,
	ACCOUNTANT,
	GUARDIAN
}
