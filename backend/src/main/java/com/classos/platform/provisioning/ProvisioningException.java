package com.classos.platform.provisioning;

/** Lỗi khi tạo schema, mang mã lỗi cố định. Thông điệp và nguyên nhân gốc chỉ để ghi log nội bộ. */
public class ProvisioningException extends RuntimeException {

	private final ProvisionErrorCode errorCode;

	public ProvisioningException(ProvisionErrorCode errorCode, String message, Throwable cause) {
		super(message, cause);
		this.errorCode = errorCode;
	}

	public ProvisioningException(ProvisionErrorCode errorCode, String message) {
		this(errorCode, message, null);
	}

	public ProvisionErrorCode getErrorCode() {
		return errorCode;
	}

}
