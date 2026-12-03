package com.classos.tenancy;

import java.util.UUID;

/**
 * Đối tượng gắn với đúng một tenant, được bộ kiểm quyền đặt vào request attribute {@link #REQUEST_ATTRIBUTE} SAU khi đã
 * kiểm membership, quyền và trạng thái tenant. {@link TenantContextSource} chỉ cần biết tenantId nên đọc qua interface này,
 * không phụ thuộc vào module identity (AccessContext implements nó). Không bao giờ tạo từ dữ liệu client gửi.
 */
public interface TenantScoped {

	/** Khóa request attribute; một nơi duy nhất để bên ghi (security) và bên đọc (tenancy) luôn khớp. */
	String REQUEST_ATTRIBUTE = TenantScoped.class.getName();

	UUID tenantId();

}
