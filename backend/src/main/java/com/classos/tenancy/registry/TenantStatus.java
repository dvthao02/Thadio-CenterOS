package com.classos.tenancy.registry;

import java.util.EnumSet;
import java.util.Set;

/**
 * Trạng thái tenant; khớp ràng buộc {@code ck_tenants_status} (V001). Đây là bảng chuyển trạng thái đầy đủ,
 * gồm cả các bước chỉ hệ thống được làm (TASK-010). Quản trị viên chỉ làm được tập con, xem {@link TenantAction}.
 */
public enum TenantStatus {
	PROVISIONING,
	ACTIVE,
	FAILED,
	SUSPENDED,
	ARCHIVED;

	/** Các trạng thái có thể chuyển tới từ trạng thái này. {@code ARCHIVED} là điểm cuối. */
	public Set<TenantStatus> allowedTargets() {
		return switch (this) {
			case PROVISIONING -> EnumSet.of(ACTIVE, FAILED);
			case ACTIVE -> EnumSet.of(SUSPENDED, ARCHIVED);
			case FAILED -> EnumSet.of(PROVISIONING, ARCHIVED);
			case SUSPENDED -> EnumSet.of(ACTIVE, ARCHIVED);
			case ARCHIVED -> EnumSet.noneOf(TenantStatus.class);
		};
	}

	public boolean canTransitionTo(TenantStatus target) {
		return allowedTargets().contains(target);
	}

}
