package com.classos.tenancy;

/**
 * Giá trị {@code search_path} cho transaction tenant: {@code pg_catalog, tnxxxxxx}. {@code pg_catalog} đứng trước và nêu tường
 * minh (đối tượng hệ thống không bị schema tenant che khuất); schema {@code public}, schema tạm và schema của tenant khác
 * không bao giờ có trong danh sách (AGENTS.md §6.3).
 */
public final class TenantSearchPath {

	/** Giá trị mặc định của mọi connection trong pool tenant: không schema nghiệp vụ nào, nên truy vấn ngoài transaction tenant thất bại. */
	public static final String DEFAULT = "pg_catalog";

	private TenantSearchPath() {
	}

	public static String valueFor(String schemaName) {
		if (!TenantSchemaName.isValid(schemaName)) {
			throw new IllegalArgumentException("Tên schema tenant không đúng định dạng.");
		}
		return DEFAULT + ", " + schemaName;
	}

}
