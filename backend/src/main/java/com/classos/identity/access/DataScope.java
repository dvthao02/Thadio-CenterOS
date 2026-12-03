package com.classos.identity.access;

/**
 * Phạm vi dữ liệu của một role trong tenant. TASK-008 chỉ cung cấp loại phạm vi;
 * việc lọc thật (lớp được phân công, con có liên kết giám hộ) do module nghiệp vụ làm từ TASK-014.
 */
public enum DataScope {
	/** Toàn tổ chức (OWNER, MANAGER, ACCOUNTANT). */
	ORGANIZATION,
	/** Lớp được phân công (TEACHER). */
	ASSIGNED_CLASSES,
	/** Con có liên kết giám hộ hợp lệ (GUARDIAN). */
	LINKED_CHILDREN
}
