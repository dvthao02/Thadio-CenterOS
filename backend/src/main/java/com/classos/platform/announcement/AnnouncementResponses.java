package com.classos.platform.announcement;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

public final class AnnouncementResponses {

	private AnnouncementResponses() {
	}

	/** Cho quản trị platform. {@code state}: SCHEDULED, ACTIVE, ENDED hoặc STOPPED. */
	public record AdminItem(UUID id, UUID tenantId, String tenantName, String audience, String level, String title, String body, LocalDate startsOn,
			LocalDate endsOn, String state, String createdByName, OffsetDateTime createdAt) {
	}

	/** Cho nhân sự trung tâm: chỉ nội dung, không lộ người đăng hay phạm vi gửi. */
	public record Notice(UUID id, String level, String title, String body, LocalDate endsOn) {
	}

}
