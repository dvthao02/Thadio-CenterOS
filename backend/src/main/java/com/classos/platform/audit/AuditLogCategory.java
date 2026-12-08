package com.classos.platform.audit;

/** Đăng nhập nhiều hơn hẳn thao tác quản trị nên tách hai nhóm để không che nhau. */
public enum AuditLogCategory {
	CHANGES,
	SIGN_IN
}
