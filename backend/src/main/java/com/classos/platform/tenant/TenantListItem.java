package com.classos.platform.tenant;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

import com.classos.tenancy.registry.TenantStatus;

/**
 * Mục danh sách: thông tin tổ chức, một chủ đại diện (kèm tổng số chủ) và thuê bao đang sống.
 * {@code planName}, {@code subscriptionState} (TRIAL, ACTIVE, EXPIRED) rỗng nếu không có thuê bao. Không có liên hệ.
 */
public record TenantListItem(
		UUID id,
		String slug,
		String name,
		TenantStatus status,
		OffsetDateTime createdAt,
		OffsetDateTime updatedAt,
		String ownerName,
		int ownerCount,
		String planName,
		String subscriptionState,
		LocalDate endsOn) {
}
