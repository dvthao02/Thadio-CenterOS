package com.classos.management.shared;

import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;

import com.classos.identity.access.AccessContext;
import com.classos.tenancy.TenantScoped;

/**
 * Quyền của request hiện tại. Phải đọc BÊN TRONG thân handler: bộ kiểm quyền (method security) chạy sau khi Spring đã giải quyết tham số
 * nên {@code @RequestAttribute} sẽ không thấy giá trị. Thiếu context nghĩa là handler chưa được bảo vệ bằng {@code @RequireTenantPermission}: đóng cửa.
 */
public final class CurrentAccess {

	private CurrentAccess() {
	}

	public static AccessContext get() {
		Object value = RequestContextHolder.currentRequestAttributes().getAttribute(TenantScoped.REQUEST_ATTRIBUTE, RequestAttributes.SCOPE_REQUEST);
		if (value instanceof AccessContext access) {
			return access;
		}
		throw new IllegalStateException("Không có AccessContext: handler thiếu @RequireTenantPermission");
	}

}
