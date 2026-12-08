package com.classos.platform.backup;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public final class BackupResponses {

	private BackupResponses() {
	}

	/** Chỉ có tên tệp, không có đường dẫn trên máy chủ. */
	public record Run(UUID id, String source, String status, String requestedByName, OffsetDateTime requestedAt, OffsetDateTime startedAt,
			OffsetDateTime finishedAt, String fileName, Long sizeBytes, String errorCode, OffsetDateTime restoreCheckedAt) {
	}

	/** {@code stale}: chưa có bản sao lưu thành công nào trong 24 giờ qua. */
	public record Overview(List<Run> items, int page, int size, long totalItems, OffsetDateTime lastSuccessAt, boolean stale, boolean workerAlive) {
	}

}
