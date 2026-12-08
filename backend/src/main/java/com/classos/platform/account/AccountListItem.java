package com.classos.platform.account;

import java.time.OffsetDateTime;
import java.util.UUID;

public record AccountListItem(
		UUID id,
		String displayName,
		String email,
		String phone,
		String status,
		OffsetDateTime createdAt,
		OffsetDateTime lastSignInAt,
		boolean hasMfa,
		boolean hasPlatformRole,
		int tenantCount) {

	static AccountListItem of(AccountRow row) {
		return new AccountListItem(row.getId(), row.getDisplayName(), row.getEmail(), row.getPhone(), row.getStatus(),
				row.getCreatedAt(), row.getLastSignInAt(), row.isHasMfa(), row.isHasPlatformRole(), row.getTenantCount());
	}

}
