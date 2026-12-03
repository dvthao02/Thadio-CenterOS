package com.classos.tenancy;

/**
 * Thiếu hoặc xung đột context tenant khi bắt đầu transaction tenant. Đây là lỗi lập trình hoặc cấu hình (không phải lỗi của
 * client), nên API trả 500 chung chung; hệ thống đóng cửa thay vì đoán tenant.
 */
public class TenantContextException extends RuntimeException {

	public TenantContextException(String message) {
		super(message);
	}

}
