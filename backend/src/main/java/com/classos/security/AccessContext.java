package com.classos.security;

import java.util.Set;
import java.util.UUID;

/**
 * Kết quả kiểm tra quyền của request hiện tại trong một tenant. Chỉ được tạo từ DB (membership + role),
 * không bao giờ từ dữ liệu client gửi. Lưu ở request attribute {@link #REQUEST_ATTRIBUTE} để service dùng lại
 * (ví dụ lọc dữ liệu theo {@code dataScopes}) mà không truy vấn lần hai.
 */
public record AccessContext(
		UUID tenantId,
		UUID userId,
		UUID membershipId,
		Set<String> roles,
		Set<Permission> permissions,
		Set<DataScope> dataScopes) {

	public static final String REQUEST_ATTRIBUTE = AccessContext.class.getName();

	public boolean has(Permission permission) {
		return permissions.contains(permission);
	}

}
