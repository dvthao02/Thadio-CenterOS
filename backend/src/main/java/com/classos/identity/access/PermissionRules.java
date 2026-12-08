package com.classos.identity.access;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Collection;
import java.util.Deque;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.classos.common.error.ApiException;
import com.classos.common.error.ErrorCode;

import static com.classos.identity.access.Permission.*;

/**
 * Quy tắc khi tích quyền cho một vai: quyền nào vai tự thêm không được nhận, quyền nào kéo theo quyền xem, quyền nào luôn có.
 * Frontend lấy quy tắc này từ API để tích hộ; ở đây mới là nơi quyết định.
 */
public final class PermissionRules {

	/** Vai trung tâm nào cũng có (thông báo của ClassOS và danh sách chi nhánh dựa vào quyền này). */
	public static final Permission TENANT_BASE = BRANCH_READ;
	/** Vai nhân viên ClassOS nào cũng có: quyền vào Admin Portal. */
	public static final Permission PLATFORM_BASE = PLATFORM_TENANT_READ;

	/** Chỉ chủ trung tâm (hoặc cổng phụ huynh) có; không tích được cho vai nào khác. */
	private static final Set<Permission> TENANT_LOCKED = EnumSet.of(MEMBERSHIP_MANAGE, SETTINGS_MANAGE, DATA_EXPORT, PARENT_READ);

	/**
	 * Vai "chỉ lớp được giao" chỉ nhận quyền mà mọi API của nó đã lọc theo lớp được giao. Thêm quyền vào đây phải kèm test phạm vi:
	 * API không lọc (danh sách giáo viên, tạo lớp, chi nhánh...) sẽ mở ra toàn trung tâm.
	 */
	private static final Set<Permission> ASSIGNED_CLASSES_ALLOWED = EnumSet.of(BRANCH_READ, STUDENT_READ, CLASS_READ, ENROLLMENT_MANAGE,
			SCHEDULE_MANAGE, ATTENDANCE_READ, ATTENDANCE_WRITE, ATTENDANCE_ADJUST);

	private static final Map<Permission, List<Permission>> REQUIRES = new EnumMap<>(Permission.class);

	static {
		requires(BRANCH_MANAGE, BRANCH_READ);
		requires(TEACHER_MANAGE, TEACHER_READ);
		requires(STUDENT_CREATE, STUDENT_READ);
		requires(STUDENT_UPDATE, STUDENT_READ);
		requires(GUARDIAN_READ, STUDENT_READ);
		requires(GUARDIAN_MANAGE, GUARDIAN_READ);
		requires(CLASS_MANAGE, CLASS_READ);
		requires(ENROLLMENT_MANAGE, CLASS_READ, STUDENT_READ);
		requires(SCHEDULE_MANAGE, CLASS_READ);
		requires(ATTENDANCE_READ, CLASS_READ);
		requires(ATTENDANCE_WRITE, ATTENDANCE_READ);
		requires(ATTENDANCE_ADJUST, ATTENDANCE_READ);
		requires(TUITION_READ, STUDENT_READ, CLASS_READ);
		requires(TUITION_MANAGE, TUITION_READ);
		requires(TUITION_FINALIZE, TUITION_READ);
		requires(PAYMENT_READ, STUDENT_READ);
		requires(PAYMENT_RECORD, PAYMENT_READ);
		requires(REPORT_READ, STUDENT_READ, CLASS_READ);

		requires(PLATFORM_BILLING_RECORD, PLATFORM_BILLING_READ);
		requires(PLATFORM_BILLING_VOID, PLATFORM_BILLING_READ);
		requires(PLATFORM_USER_MANAGE, PLATFORM_USER_READ);
		requires(PLATFORM_USER_RECOVER, PLATFORM_USER_READ);
		requires(PLATFORM_SUPPORT_MANAGE, PLATFORM_SUPPORT_READ);
		requires(PLATFORM_ANNOUNCEMENT_MANAGE, PLATFORM_SUPPORT_READ);
		requires(PLATFORM_DIAGNOSTICS_MANAGE, PLATFORM_DIAGNOSTICS_READ);
		requires(PLATFORM_BACKUP_MANAGE, PLATFORM_BACKUP_READ);
	}

	private PermissionRules() {
	}

	/** Một quyền tích được và các quyền được tích kèm. */
	public record Item(String code, List<String> requires) {
	}

	/** Quyền tích được cho vai nhân viên ClassOS. */
	public static List<Item> platformItems() {
		return items(EnumSet.copyOf(Arrays.stream(Permission.values())
				.filter(permission -> permission.isPlatform() && permission != PLATFORM_ACCESS_MANAGE).toList()));
	}

	/** Quyền tích được cho vai trong trung tâm có phạm vi {@code scope}. */
	public static List<Item> tenantItems(DataScope scope) {
		EnumSet<Permission> allowed = EnumSet.noneOf(Permission.class);
		for (Permission permission : Permission.values()) {
			if (isAllowedInTenant(permission, scope)) {
				allowed.add(permission);
			}
		}
		return items(allowed);
	}

	/** Bộ quyền đầy đủ của một vai nhân viên ClassOS: thêm quyền nền và quyền kéo theo; mã không tích được thì từ chối. */
	public static Set<Permission> platformRole(Collection<String> requested) {
		return close(requested, PLATFORM_BASE, permission -> permission.isPlatform() && permission != PLATFORM_ACCESS_MANAGE);
	}

	/** Bộ quyền đầy đủ của một vai trong trung tâm. */
	public static Set<Permission> tenantRole(Collection<String> requested, DataScope scope) {
		return close(requested, TENANT_BASE, permission -> isAllowedInTenant(permission, scope));
	}

	private static boolean isAllowedInTenant(Permission permission, DataScope scope) {
		return !permission.isPlatform() && !TENANT_LOCKED.contains(permission)
				&& (scope != DataScope.ASSIGNED_CLASSES || ASSIGNED_CLASSES_ALLOWED.contains(permission));
	}

	private static Set<Permission> close(Collection<String> requested, Permission base, java.util.function.Predicate<Permission> allowed) {
		EnumSet<Permission> result = EnumSet.noneOf(Permission.class);
		Deque<Permission> pending = new ArrayDeque<>();
		pending.add(base);
		for (String code : requested) {
			pending.add(Permission.fromCode(code).filter(allowed).orElseThrow(() -> new ApiException(ErrorCode.VALIDATION_FAILED,
					"Vai này không được nhận quyền: " + (Permission.fromCode(code).isPresent() ? code : "mã không hợp lệ") + ".")));
		}
		while (!pending.isEmpty()) {
			Permission next = pending.pop();
			if (result.add(next)) {
				pending.addAll(REQUIRES.getOrDefault(next, List.of()));
			}
		}
		return result;
	}

	private static List<Item> items(Set<Permission> permissions) {
		return permissions.stream()
				.map(permission -> new Item(permission.code(),
						REQUIRES.getOrDefault(permission, List.of()).stream().map(Permission::code).toList()))
				.toList();
	}

	private static void requires(Permission permission, Permission... others) {
		REQUIRES.put(permission, List.of(others));
	}

}
