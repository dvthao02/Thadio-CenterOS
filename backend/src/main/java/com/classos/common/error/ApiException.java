package com.classos.common.error;

/**
 * Lỗi nghiệp vụ có mã ổn định. {@code message} là thông điệp an toàn để hiển thị cho người dùng:
 * không được chứa SQL, tên bảng, đường dẫn hay dữ liệu cá nhân.
 */
public class ApiException extends RuntimeException {

	private final ErrorCode errorCode;

	public ApiException(ErrorCode errorCode, String safeMessage) {
		super(safeMessage);
		this.errorCode = errorCode;
	}

	public ErrorCode getErrorCode() {
		return errorCode;
	}

}
