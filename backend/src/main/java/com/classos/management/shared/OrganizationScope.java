package com.classos.management.shared;

import com.classos.identity.access.AccessContext;
import com.classos.identity.access.DataScope;

/**
 * Quy tắc phạm vi dữ liệu dùng chung. Người chỉ có phạm vi "lớp được phân công" (TEACHER) hoặc "con có liên kết" (GUARDIAN) CHƯA được
 * xem hồ sơ toàn tổ chức: các module lọc theo lớp/giám hộ chưa có (TASK-016/024) nên đóng cửa (danh sách rỗng, từng hồ sơ 404) thay vì lộ hết.
 */
public final class OrganizationScope {

	private OrganizationScope() {
	}

	public static boolean covers(AccessContext access) {
		return access.dataScopes().contains(DataScope.ORGANIZATION);
	}

}
