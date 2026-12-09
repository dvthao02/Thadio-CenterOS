package com.classos.audit;

/** Hành động được ghi audit. Mã dạng {@code nhom.hanh_dong} khớp ràng buộc {@code ck_audit_events_action_format}. */
public enum AuditAction {

	TENANT_CREATED("tenant.created", "tenant"),
	TENANT_UPDATED("tenant.updated", "tenant"),
	TENANT_SUSPENDED("tenant.suspended", "tenant"),
	TENANT_REACTIVATED("tenant.reactivated", "tenant"),
	TENANT_ARCHIVED("tenant.archived", "tenant"),
	TENANT_PROVISIONED("tenant.provisioned", "tenant"),
	TENANT_PROVISIONING_FAILED("tenant.provisioning_failed", "tenant"),
	TENANT_PROVISION_RETRIED("tenant.provision_retried", "tenant"),
	MEMBERSHIP_GRANTED("membership.granted", "membership"),
	MEMBERSHIP_ROLES_CHANGED("membership.roles_changed", "membership"),
	MEMBERSHIP_REVOKED("membership.revoked", "membership"),
	LOGIN_SUCCEEDED("user.login_succeeded", "user"),
	LOGIN_FAILED("user.login_failed", "user"),
	LOGIN_LOCKED("user.login_locked", "user"),
	USER_CREATED("user.created", "user"),
	USER_DISABLED("user.disabled", "user"),
	USER_ENABLED("user.enabled", "user"),
	SESSIONS_REVOKED("user.sessions_revoked", "user"),
	MFA_RESET("user.mfa_reset", "user"),
	PLATFORM_ADMIN_GRANTED("platform_admin.granted", "user"),
	PLATFORM_ADMIN_REVOKED("platform_admin.revoked", "user"),
	PASSWORD_CHANGED("user.password_changed", "user"),
	PASSWORD_LINK_ISSUED("user.password_link_issued", "user"),
	PASSWORD_RESET_BY_LINK("user.password_reset_by_link", "user"),
	MFA_ENABLED("user.mfa_enabled", "user"),
	MFA_DISABLED("user.mfa_disabled", "user"),
	SUBSCRIPTION_CHANGED("subscription.changed", "subscription"),
	SUBSCRIPTION_CANCELLED("subscription.cancelled", "subscription"),
	REGISTRATION_APPROVED("registration.approved", "registration_request"),
	REGISTRATION_REJECTED("registration.rejected", "registration_request"),
	RENEWAL_REMINDED("renewal.reminded", "tenant"),
	SAAS_PAYMENT_RECORDED("saas_payment.recorded", "saas_payment"),
	SAAS_PAYMENT_VOIDED("saas_payment.voided", "saas_payment"),
	PLAN_UPDATED("plan.updated", "plan"),
	PLAN_CREATED("plan.created", "plan"),
	CENTER_LIST_EXPORTED("subscription.exported", "subscription"),
	PAYMENT_LIST_EXPORTED("saas_payment.exported", "saas_payment"),
	ANNOUNCEMENT_PUBLISHED("announcement.published", "announcement"),
	ANNOUNCEMENT_STOPPED("announcement.stopped", "announcement"),
	BILLING_SETTINGS_UPDATED("billing_settings.updated", "billing_settings"),
	BACKUP_REQUESTED("backup.requested", "backup"),
	SUPPORT_CASE_CREATED("support_case.created", "support_case"),
	SUPPORT_CASE_STATUS_CHANGED("support_case.status_changed", "support_case"),
	CARE_NOTE_CREATED("care_note.created", "care_note"),
	CARE_FOLLOW_UP_DONE("care_note.follow_up_done", "care_note"),
	STAFF_ROLE_CREATED("staff_role.created", "staff_role"),
	STAFF_ROLE_UPDATED("staff_role.updated", "staff_role"),
	STAFF_ROLE_DELETED("staff_role.deleted", "staff_role"),
	STAFF_ROLES_ASSIGNED("staff_role.assigned", "user"),
	TENANT_ROLE_PERMISSIONS_CHANGED("tenant_role.permissions_changed", "tenant"),
	TENANT_ROLE_CREATED("tenant_role.created", "tenant_role"),
	TENANT_ROLE_UPDATED("tenant_role.updated", "tenant_role"),
	TENANT_ROLE_DELETED("tenant_role.deleted", "tenant_role");

	private final String code;
	private final String targetType;

	AuditAction(String code, String targetType) {
		this.code = code;
		this.targetType = targetType;
	}

	public String code() {
		return code;
	}

	public String targetType() {
		return targetType;
	}

}
