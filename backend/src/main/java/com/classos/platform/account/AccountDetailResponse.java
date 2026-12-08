package com.classos.platform.account;

import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/** Chi tiết tài khoản. {@code isCurrentUser}: tài khoản của chính người đang xem (không tự thao tác được). */
public record AccountDetailResponse(
		UUID id,
		String displayName,
		String email,
		String phone,
		String status,
		OffsetDateTime createdAt,
		OffsetDateTime lastSignInAt,
		boolean hasMfa,
		boolean hasPlatformRole,
		boolean isFullAdmin,
		boolean isCurrentUser,
		int activeSessionCount,
		List<Membership> memberships) {

	public record Membership(UUID tenantId, String tenantName, String slug, String status, List<String> roles) {
	}

	static AccountDetailResponse of(AccountRow row, boolean isCurrentUser, List<AccountMembershipRow> memberships) {
		return new AccountDetailResponse(row.getId(), row.getDisplayName(), row.getEmail(), row.getPhone(), row.getStatus(),
				row.getCreatedAt(), row.getLastSignInAt(), row.isHasMfa(), row.isHasPlatformRole(), row.isFullAdmin(), isCurrentUser,
				row.getActiveSessionCount(),
				memberships.stream().map(item -> new Membership(item.getTenantId(), item.getTenantName(), item.getSlug(),
						item.getStatus(), item.getRoles().isEmpty() ? List.of() : Arrays.asList(item.getRoles().split(","))))
						.toList());
	}

}
