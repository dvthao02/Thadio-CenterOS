package com.classos.platform.provisioning;

/**
 * Mã lỗi cố định của một lần tạo schema; khớp ràng buộc {@code ck_provision_jobs_error_code} (V005).
 * Chỉ mã này được lưu và trả ra API; thông điệp ngoại lệ (có thể chứa SQL) chỉ nằm trong log kèm traceId.
 */
public enum ProvisionErrorCode {
	/** Flyway không chạy hết migration tenant. */
	MIGRATION_FAILED,
	/** Schema đã tồn tại nhưng không phải do hệ thống tạo (không có lịch sử Flyway mà chứa đối tượng, hoặc chủ sở hữu lạ). */
	SCHEMA_CONFLICT,
	/** Migration xong nhưng kiểm tra sau cùng không đạt (thiếu chi nhánh mặc định, quyền sai...). */
	VERIFICATION_FAILED,
	/** Job bị nhận quá số lần cho phép (worker liên tục chết giữa chừng). */
	ATTEMPTS_EXCEEDED,
	/** Lúc kết thúc, tenant không còn ở PROVISIONING (bị đổi bởi nơi khác). */
	TENANT_STATE_CHANGED,
	/** Lỗi không lường trước (mất kết nối, tên schema sai định dạng...). */
	UNEXPECTED
}
