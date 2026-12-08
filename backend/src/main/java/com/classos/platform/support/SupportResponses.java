package com.classos.platform.support;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public final class SupportResponses {

	private SupportResponses() {
	}

	public record Item(UUID id, UUID tenantId, String tenantName, String title, String status, String createdByName, OffsetDateTime createdAt,
			OffsetDateTime updatedAt, int version) {
	}

	public record Note(UUID id, String body, String createdByName, OffsetDateTime createdAt) {
	}

	public record Detail(Item item, List<Note> notes) {
	}

}
