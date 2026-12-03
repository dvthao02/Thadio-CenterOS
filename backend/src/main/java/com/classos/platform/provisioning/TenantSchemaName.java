package com.classos.platform.provisioning;

/**
 * Kiểm tra tên schema trước khi ghép vào câu lệnh DDL (tên đối tượng không bind được tham số như giá trị).
 * Định dạng khớp {@code ck_tenants_schema_name_format}: {@code tn} + 6 ký tự {@code [a-z0-9]}. Tên luôn lấy từ
 * {@code platform.tenants}, không bao giờ từ client; kiểm tra này là lớp chặn thứ hai, rồi vẫn đặt trong dấu nháy kép.
 */
final class TenantSchemaName {

	private TenantSchemaName() {
	}

	static String requireValid(String schemaName) {
		if (!com.classos.tenancy.TenantSchemaName.isValid(schemaName)) {
			throw new ProvisioningException(ProvisionErrorCode.UNEXPECTED, "Tên schema không đúng định dạng.");
		}
		return schemaName;
	}

	/** Trả tên đã kiểm tra, đặt trong dấu nháy kép để dùng làm định danh trong DDL. */
	static String quoted(String schemaName) {
		return "\"" + requireValid(schemaName) + "\"";
	}

}
