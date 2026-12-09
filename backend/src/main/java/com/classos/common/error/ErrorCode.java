package com.classos.common.error;

import org.springframework.http.HttpStatus;

/**
 * Mã lỗi ổn định trả về cho client (trường {@code code} của Problem Details).
 * Frontend dựa vào mã này, không dựa vào câu chữ. Đổi tên mã là thay đổi hợp đồng API.
 */
public enum ErrorCode {

	VALIDATION_FAILED(HttpStatus.BAD_REQUEST, "Dữ liệu gửi lên không hợp lệ"),
	MALFORMED_REQUEST(HttpStatus.BAD_REQUEST, "Yêu cầu không đúng định dạng"),
	RESOURCE_NOT_FOUND(HttpStatus.NOT_FOUND, "Không tìm thấy tài nguyên"),
	METHOD_NOT_ALLOWED(HttpStatus.METHOD_NOT_ALLOWED, "Phương thức không được hỗ trợ"),
	UNSUPPORTED_MEDIA_TYPE(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Kiểu dữ liệu không được hỗ trợ"),
	RESOURCE_CONFLICT(HttpStatus.CONFLICT, "Dữ liệu xung đột với dữ liệu đã có"),
	ACCOUNT_EXISTS(HttpStatus.CONFLICT, "Email hoặc số điện thoại đã có tài khoản"),
	UNAUTHENTICATED(HttpStatus.UNAUTHORIZED, "Cần đăng nhập"),
	// Một mã duy nhất cho mọi lý do đăng nhập thất bại (sai mật khẩu, không có tài khoản, đang bị khóa, bị vô hiệu)
	// để không lộ tài khoản có tồn tại hay không.
	INVALID_CREDENTIALS(HttpStatus.UNAUTHORIZED, "Thông tin đăng nhập không đúng"),
	// Mật khẩu đúng nhưng tài khoản bật MFA mà request chưa kèm mã: client hiện ô nhập mã rồi gửi lại.
	MFA_REQUIRED(HttpStatus.UNAUTHORIZED, "Cần mã xác thực hai lớp"),
	INVALID_MFA_CODE(HttpStatus.UNAUTHORIZED, "Mã xác thực hai lớp không đúng"),
	// Quản trị platform chưa bật MFA khi hệ thống yêu cầu: phải đăng ký MFA trước khi dùng API platform.
	MFA_ENROLLMENT_REQUIRED(HttpStatus.FORBIDDEN, "Cần bật xác thực hai lớp để dùng chức năng quản trị"),
	PASSWORD_LINK_INVALID(HttpStatus.GONE, "Link không còn dùng được"),
	RATE_LIMITED(HttpStatus.TOO_MANY_REQUESTS, "Quá nhiều yêu cầu"),
	ACCESS_DENIED(HttpStatus.FORBIDDEN, "Không có quyền thực hiện thao tác này"),
	CSRF_REJECTED(HttpStatus.FORBIDDEN, "Yêu cầu bị từ chối do thiếu hoặc sai mã CSRF"),
	SLUG_UNAVAILABLE(HttpStatus.CONFLICT, "Slug không khả dụng"),
	TENANT_UNAVAILABLE(HttpStatus.FORBIDDEN, "Tổ chức hiện không hoạt động"),
	LAST_OWNER_REQUIRED(HttpStatus.CONFLICT, "Tổ chức phải còn ít nhất một chủ sở hữu"),
	NOTHING_TO_BILL(HttpStatus.CONFLICT, "Không có khoản phí nào để lập hóa đơn trong kỳ này"),
	PAYMENT_EXCEEDS_OUTSTANDING(HttpStatus.CONFLICT, "Số tiền thu vượt số còn phải thu"),
	IDEMPOTENCY_KEY_REUSED(HttpStatus.CONFLICT, "Idempotency-Key đã được dùng cho một yêu cầu khác"),
	PLAN_LIMIT_REACHED(HttpStatus.CONFLICT, "Đã đạt giới hạn của gói dịch vụ"),
	TENANT_NOT_FOUND(HttpStatus.NOT_FOUND, "Không tìm thấy tổ chức"),
	REQUEST_REJECTED(HttpStatus.BAD_REQUEST, "Yêu cầu bị từ chối"),
	INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "Đã xảy ra lỗi hệ thống");

	private final HttpStatus status;
	private final String title;

	ErrorCode(HttpStatus status, String title) {
		this.status = status;
		this.title = title;
	}

	public HttpStatus status() {
		return status;
	}

	public String title() {
		return title;
	}

}
