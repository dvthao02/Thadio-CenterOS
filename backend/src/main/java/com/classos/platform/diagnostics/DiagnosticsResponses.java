package com.classos.platform.diagnostics;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

final class DiagnosticsResponses {

	private DiagnosticsResponses() {
	}

	record Item(UUID id, String source, String severity, String errorType, String message, String location, String appVersion,
			long occurrences, OffsetDateTime firstSeenAt, OffsetDateTime lastSeenAt, String status) {

		static Item of(ErrorEvent event) {
			return new Item(event.getId(), event.getSource(), event.getSeverity(), event.getErrorType(), event.getMessage(), event.getLocation(),
					event.getAppVersion(), event.getOccurrences(), event.getFirstSeenAt(), event.getLastSeenAt(), event.getStatus());
		}

	}

	record Occurrence(OffsetDateTime occurredAt, String traceId, String requestMethod, String requestPath, UUID userId, UUID tenantId,
			String tenantName, String appVersion) {

		static Occurrence of(ErrorOccurrence row) {
			return new Occurrence(row.getOccurredAt(), row.getTraceId(), row.getRequestMethod(), row.getRequestPath(), row.getUserId(),
					row.getTenantId(), row.getTenantName(), row.getAppVersion());
		}

	}

	record Detail(Item item, String stackTrace, OffsetDateTime statusChangedAt, String statusChangedByName, List<Occurrence> recent) {
	}

}
