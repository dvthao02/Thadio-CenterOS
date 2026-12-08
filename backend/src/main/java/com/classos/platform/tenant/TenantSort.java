package com.classos.platform.tenant;

/** Cách sắp xếp danh sách tổ chức. Client chỉ chọn trong danh sách này; câu ORDER BY nằm trong XML. */
public enum TenantSort {
	NEWEST,
	OLDEST,
	NAME,
	RECENTLY_UPDATED
}
