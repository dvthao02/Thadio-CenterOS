package com.classos.platform.role;

import java.util.UUID;

/** Một nhân viên ClassOS; {@code roleIds} là id vai tự thêm nối bằng dấu phẩy (MyBatis điền thẳng vào các trường). */
class StaffRow {

	UUID userId;
	String displayName;
	String email;
	String phone;
	String status;
	boolean fullAdmin;
	int tenantCount;
	String roleIds;

}
