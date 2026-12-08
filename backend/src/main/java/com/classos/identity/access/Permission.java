package com.classos.identity.access;

import java.util.Arrays;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Mã permission. Tên là nguồn chân lý trong code (dùng cho annotation, kiểm tra kiểu lúc biên dịch);
 * ánh xạ role → permission nằm trong DB (migration V003). Test {@code RbacMatrixIT} bảo đảm hai bên luôn khớp nhau.
 */
public enum Permission {

	MEMBERSHIP_MANAGE("membership.manage"),
	BRANCH_READ("branch.read"),
	BRANCH_MANAGE("branch.manage"),
	TEACHER_READ("teacher.read"),
	TEACHER_MANAGE("teacher.manage"),
	STUDENT_READ("student.read"),
	STUDENT_CREATE("student.create"),
	STUDENT_UPDATE("student.update"),
	GUARDIAN_MANAGE("guardian.manage"),
	CLASS_READ("class.read"),
	CLASS_MANAGE("class.manage"),
	ENROLLMENT_MANAGE("enrollment.manage"),
	SCHEDULE_MANAGE("schedule.manage"),
	ATTENDANCE_READ("attendance.read"),
	ATTENDANCE_WRITE("attendance.write"),
	ATTENDANCE_ADJUST("attendance.adjust"),
	TUITION_READ("tuition.read"),
	TUITION_MANAGE("tuition.manage"),
	TUITION_FINALIZE("tuition.finalize"),
	PAYMENT_READ("payment.read"),
	PAYMENT_RECORD("payment.record"),
	REPORT_READ("report.read"),
	PARENT_READ("parent.read"),
	SETTINGS_MANAGE("settings.manage"),
	DATA_EXPORT("data.export"),

	PLATFORM_TENANT_READ("platform.tenant.read"),
	PLATFORM_TENANT_MANAGE("platform.tenant.manage"),
	PLATFORM_USER_MANAGE("platform.user.manage"),
	PLATFORM_AUDIT_READ("platform.audit.read"),
	PLATFORM_BILLING_MANAGE("platform.billing.manage"),
	PLATFORM_SETTINGS_MANAGE("platform.settings.manage"),
	PLATFORM_BACKUP_MANAGE("platform.backup.manage"),
	PLATFORM_SUPPORT_MANAGE("platform.support.manage"),
	PLATFORM_DIAGNOSTICS_MANAGE("platform.diagnostics.manage");

	private static final Map<String, Permission> BY_CODE = Arrays.stream(values())
			.collect(Collectors.toUnmodifiableMap(Permission::code, Function.identity()));

	private final String code;

	Permission(String code) {
		this.code = code;
	}

	public String code() {
		return code;
	}

	/** Permission platform (quản trị SaaS), tách biệt hoàn toàn với permission của tenant. */
	public boolean isPlatform() {
		return code.startsWith("platform.");
	}

	/** Mã lạ trong DB thì bỏ qua (mặc định từ chối). */
	public static Optional<Permission> fromCode(String code) {
		return Optional.ofNullable(BY_CODE.get(code));
	}

}
