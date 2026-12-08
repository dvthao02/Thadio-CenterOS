package com.classos.platform.system;

import java.time.OffsetDateTime;
import java.util.List;

import com.classos.common.web.PageResponse;
import com.classos.common.web.RequestMetrics;

final class SystemResponses {

	private SystemResponses() {
	}

	/** {@code worker} là null khi worker chưa từng chạy; {@code lastBackupAt} là null khi chưa có bản sao lưu thành công. */
	record Health(Worker worker, JobCounts jobs, Server server, RequestMetrics.Snapshot requests, List<Pool> pools, long openErrors,
			OffsetDateTime lastBackupAt) {
	}

	/** Tiến trình API đang trả lời. Đĩa là ổ chứa thư mục chạy ứng dụng. */
	record Server(String appVersion, OffsetDateTime startedAt, long memoryUsedBytes, long memoryMaxBytes, long diskFreeBytes,
			long diskTotalBytes) {
	}

	record Pool(String name, int active, int idle, int max, int waiting) {
	}

	record Worker(OffsetDateTime startedAt, OffsetDateTime lastSeenAt, boolean isAlive) {
	}

	record Schemas(String latestVersion, long problemCount, PageResponse<SchemaRow> tenants) {
	}

}
