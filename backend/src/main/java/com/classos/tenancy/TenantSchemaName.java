package com.classos.tenancy;

import java.util.regex.Pattern;

/**
 * Định dạng tên schema tenant: {@code tn} + 6 ký tự {@code [a-z0-9]} (khớp {@code ck_tenants_schema_name_format}, ADR-006).
 * Một nguồn duy nhất cho mọi nơi ghép tên schema vào SQL hay {@code search_path}; tên luôn lấy từ {@code platform.tenants}.
 */
public final class TenantSchemaName {

	private static final Pattern FORMAT = Pattern.compile("^tn[a-z0-9]{6}$");

	private TenantSchemaName() {
	}

	public static boolean isValid(String schemaName) {
		return schemaName != null && FORMAT.matcher(schemaName).matches();
	}

}
