package com.classos.tenancy;

import java.util.UUID;

/**
 * Mức dùng của một tổ chức, CHỈ là con số tổng. Giao diện nằm ở tầng nền để vùng platform hỏi được mà không phụ thuộc
 * management và không đọc bản ghi nào của tổ chức; hiện thực nằm ở management.
 */
public interface TenantUsage {

	/** Số học viên đang hoạt động. Tổ chức không ACTIVE bị từ chối như mọi truy cập tenant khác. */
	long activeStudents(UUID tenantId);

}
