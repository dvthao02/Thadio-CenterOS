package com.classos.platform.tenant;

import java.util.EnumSet;
import java.util.Set;

import com.classos.tenancy.registry.TenantStatus;
import com.classos.audit.AuditAction;

/**
 * Thao tác đổi trạng thái do quản trị platform thực hiện qua API. Chuyển trạng thái do hệ thống làm
 * (PROVISIONING sang ACTIVE/FAILED, FAILED sang PROVISIONING) thuộc TASK-010 và không nằm ở đây.
 */
public enum TenantAction {

	SUSPEND(TenantStatus.SUSPENDED, EnumSet.of(TenantStatus.ACTIVE), AuditAction.TENANT_SUSPENDED),
	REACTIVATE(TenantStatus.ACTIVE, EnumSet.of(TenantStatus.SUSPENDED), AuditAction.TENANT_REACTIVATED),
	ARCHIVE(TenantStatus.ARCHIVED, EnumSet.of(TenantStatus.ACTIVE, TenantStatus.SUSPENDED, TenantStatus.FAILED),
			AuditAction.TENANT_ARCHIVED);

	private final TenantStatus target;
	private final Set<TenantStatus> allowedFrom;
	private final AuditAction auditAction;

	TenantAction(TenantStatus target, Set<TenantStatus> allowedFrom, AuditAction auditAction) {
		this.target = target;
		this.allowedFrom = allowedFrom;
		this.auditAction = auditAction;
	}

	public TenantStatus target() {
		return target;
	}

	public Set<TenantStatus> allowedFrom() {
		return allowedFrom;
	}

	public AuditAction auditAction() {
		return auditAction;
	}

	public boolean isAllowedFrom(TenantStatus current) {
		return allowedFrom.contains(current);
	}

}
