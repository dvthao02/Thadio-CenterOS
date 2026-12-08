package com.classos.platform.system;

import java.time.OffsetDateTime;

import com.classos.common.web.PageResponse;

final class SystemResponses {

	private SystemResponses() {
	}

	/** {@code worker} là null khi worker chưa từng chạy. */
	record Health(Worker worker, JobCounts jobs) {
	}

	record Worker(OffsetDateTime startedAt, OffsetDateTime lastSeenAt, boolean isAlive) {
	}

	record Schemas(String latestVersion, long problemCount, PageResponse<SchemaRow> tenants) {
	}

}
