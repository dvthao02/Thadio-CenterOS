package com.classos.management.invoice;

import java.util.List;
import java.util.UUID;

/** Kết quả phát hành nhiều nháp: số đã phát hành và các nháp bị bỏ qua kèm lý do. */
public record IssueBatchResponse(int issued, List<Skipped> skipped) {

	/** {@code needsConfirmation}: chỉ vướng cảnh báo khi tính, gửi lại với {@code acceptWarnings=true} thì phát hành được. */
	public record Skipped(UUID invoiceId, String studentName, String reason, boolean needsConfirmation) {
	}

}
