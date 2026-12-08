package com.classos.platform.audit;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.UUID;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.classos.audit.AuditAction;
import com.classos.common.error.ApiException;
import com.classos.common.error.ErrorCode;
import com.classos.common.web.PageResponse;

@Service
@Profile("!migrate-platform")
class AuditLogService {

	private static final int MAX_PAGE_SIZE = 100;
	private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");

	private final AuditLogMapper mapper;

	AuditLogService(AuditLogMapper mapper) {
		this.mapper = mapper;
	}

	/** {@code from}, {@code to} là ngày theo giờ Việt Nam và đều tính cả ngày đó. */
	@Transactional(readOnly = true, transactionManager = "platformTransactionManager")
	PageResponse<AuditLogEntry> search(AuditLogCategory category, String action, UUID userId, UUID tenantId, LocalDate from, LocalDate to,
			int page, int size) {
		if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
			throw invalid("Tham số phân trang không hợp lệ: page >= 0 và 1 <= size <= " + MAX_PAGE_SIZE + ".");
		}
		if (action != null && Arrays.stream(AuditAction.values()).noneMatch(value -> value.code().equals(action))) {
			throw invalid("Hành động không tồn tại.");
		}
		if (from != null && to != null && from.isAfter(to)) {
			throw invalid("Ngày bắt đầu phải trước hoặc bằng ngày kết thúc.");
		}
		AuditLogFilter filter = new AuditLogFilter(category == null ? null : category.name(), action, userId, tenantId,
				startOf(from), to == null ? null : startOf(to).plusDays(1));
		return new PageResponse<>(mapper.search(filter, size, (long) page * size), page, size, mapper.count(filter));
	}

	private static OffsetDateTime startOf(LocalDate date) {
		if (date == null) {
			return null;
		}
		if (date.getYear() < 2000 || date.getYear() > 9999) {
			throw invalid("Ngày nằm ngoài khoảng cho phép.");
		}
		return date.atStartOfDay(ZONE).toOffsetDateTime();
	}

	private static ApiException invalid(String message) {
		return new ApiException(ErrorCode.VALIDATION_FAILED, message);
	}

}
