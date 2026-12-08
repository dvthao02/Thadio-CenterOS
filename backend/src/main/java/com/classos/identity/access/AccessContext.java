package com.classos.identity.access;

import java.util.Set;
import java.util.UUID;

import com.classos.tenancy.TenantScoped;

/**
 * Kết quả kiểm tra quyền của request hiện tại trong một tenant. Chỉ được tạo từ DB (membership + role),
 * không bao giờ từ dữ liệu client gửi. Lưu ở request attribute {@link TenantScoped#REQUEST_ATTRIBUTE} để service dùng lại
 * (ví dụ lọc dữ liệu theo {@code dataScopes}) mà không truy vấn lần hai. {@code dataScopes} là phạm vi của đúng quyền mà
 * endpoint yêu cầu, không phải hợp của mọi role.
 */
public record AccessContext(
		UUID tenantId,
		UUID userId,
		UUID membershipId,
		Set<String> roles,
		Set<Permission> permissions,
		Set<DataScope> dataScopes) implements TenantScoped {

	public boolean has(Permission permission) {
		return permissions.contains(permission);
	}

}
