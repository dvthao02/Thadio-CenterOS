package com.classos.platform.diagnostics;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.classos.common.error.ApiException;
import com.classos.common.error.ErrorCode;
import com.classos.common.persistence.LikeTerms;
import com.classos.common.web.PageResponse;

@Service
@Profile("!migrate-platform")
class DiagnosticsService {

	private static final int MAX_PAGE_SIZE = 100;
	private static final int SHOWN_OCCURRENCES = 20;
	private static final int BROWSER_REPORTS_PER_MINUTE = 10;
	private static final int MAX_TRACKED_USERS = 10_000;
	private static final Pattern TRACE_ID = Pattern.compile("[0-9a-fA-F]{32}");

	private record Window(long startedAt, int count) {
	}

	private final ErrorMapper mapper;
	private final ErrorRecorder recorder;
	private final AppVersion version;
	private final Clock clock;
	// Trong bộ nhớ, như giới hạn đăng nhập: đủ cho một máy chủ API.
	private final Map<UUID, Window> browserWindows = new ConcurrentHashMap<>();

	DiagnosticsService(ErrorMapper mapper, ErrorRecorder recorder, AppVersion version, Clock clock) {
		this.mapper = mapper;
		this.recorder = recorder;
		this.version = version;
		this.clock = clock;
	}

	/** {@code query} đúng 32 ký tự hex được coi là mã hỗ trợ và tìm đúng lần lỗi đó. */
	@Transactional(readOnly = true, transactionManager = "platformTransactionManager")
	PageResponse<DiagnosticsResponses.Item> list(ErrorStatus status, ErrorSource source, String query, int page, int size) {
		if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED,
					"Tham số phân trang không hợp lệ: page >= 0 và 1 <= size <= " + MAX_PAGE_SIZE + ".");
		}
		if (query != null && query.length() > LikeTerms.MAX_LENGTH) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "Từ khóa tìm kiếm quá dài.");
		}
		String trimmed = query == null ? "" : query.strip();
		String traceId = TRACE_ID.matcher(trimmed).matches() ? trimmed.toLowerCase(java.util.Locale.ROOT) : null;
		String text = traceId == null ? LikeTerms.of(trimmed).text() : null;
		String statusName = status == null ? null : status.name();
		String sourceName = source == null ? null : source.name();
		var items = mapper.list(statusName, sourceName, text, traceId, size, (long) page * size).stream()
				.map(DiagnosticsResponses.Item::of).toList();
		return new PageResponse<>(items, page, size, mapper.count(statusName, sourceName, text, traceId));
	}

	@Transactional(readOnly = true, transactionManager = "platformTransactionManager")
	DiagnosticsResponses.Detail detail(UUID id) {
		ErrorEvent event = mapper.findById(id)
				.orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy lỗi."));
		return new DiagnosticsResponses.Detail(DiagnosticsResponses.Item.of(event), event.getStackTrace(), event.getStatusChangedAt(),
				event.getStatusChangedByName(),
				mapper.occurrences(id, SHOWN_OCCURRENCES).stream().map(DiagnosticsResponses.Occurrence::of).toList());
	}

	@Transactional(transactionManager = "platformTransactionManager")
	DiagnosticsResponses.Detail changeStatus(UUID id, ErrorStatus status, UUID actorUserId) {
		if (mapper.updateStatus(id, status.name(), actorUserId, OffsetDateTime.now(clock)) == 0) {
			throw new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy lỗi.");
		}
		return detail(id);
	}

	/** Lỗi giao diện do trình duyệt của người đã đăng nhập gửi lên; quá giới hạn thì lặng lẽ bỏ. */
	void reportFromBrowser(DiagnosticsRequests.BrowserError report, UUID userId) {
		long now = clock.millis();
		if (browserWindows.size() > MAX_TRACKED_USERS) {
			browserWindows.entrySet().removeIf(entry -> now - entry.getValue().startedAt() >= 60_000);
		}
		Window window = browserWindows.merge(userId, new Window(now, 1),
				(old, fresh) -> now - old.startedAt() >= 60_000 ? fresh : new Window(old.startedAt(), old.count() + 1));
		if (window.count() > BROWSER_REPORTS_PER_MINUTE) {
			return;
		}
		// Chỉ phần đường dẫn: query và fragment có thể chứa token hoặc từ khóa là dữ liệu cá nhân.
		String path = report.path() == null ? null : report.path().split("[?#]", 2)[0];
		var context = new CapturedError.Context(ErrorSource.WEB, version.value(), OffsetDateTime.now(clock), report.traceId(), null,
				path, userId, null);
		recorder.submit(CapturedError.fromBrowser(report.type(), report.message(), report.stack(), context));
	}

}
