package com.classos.platform.tenant;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/** {@code otherTenants}: số trung tâm khác tài khoản này đang thuộc; khóa tài khoản ảnh hưởng cả những nơi đó. */
public record TenantMemberResponse(UUID userId, String displayName, String email, String phone, String accountStatus, List<String> roles,
		List<String> customRoles, OffsetDateTime lastSignInAt, boolean hasMfa, int otherTenants) {

	static TenantMemberResponse of(TenantMemberRow row) {
		return new TenantMemberResponse(row.getUserId(), row.getDisplayName(), row.getEmail(), row.getPhone(), row.getAccountStatus(),
				lines(row.getRoles()), lines(row.getCustomRoles()), row.getLastSignInAt(), row.isHasMfa(), row.getOtherTenants());
	}

	/** SQL nối bằng ký tự xuống dòng vì tên vai tự thêm có thể chứa dấu phẩy. */
	private static List<String> lines(String joined) {
		return joined == null ? List.of() : joined.lines().toList();
	}

}
