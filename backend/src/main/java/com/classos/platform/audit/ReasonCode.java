package com.classos.platform.audit;

/**
 * Mã lý do cố định cho thao tác quản trị (tạm khóa, mở lại, lưu trữ). Cố ý không có văn bản tự do
 * để nhật ký audit không thể chứa dữ liệu cá nhân. Khớp ràng buộc {@code ck_audit_events_reason}.
 */
public enum ReasonCode {
	REQUESTED_BY_OWNER,
	NON_PAYMENT,
	POLICY_VIOLATION,
	OTHER
}
