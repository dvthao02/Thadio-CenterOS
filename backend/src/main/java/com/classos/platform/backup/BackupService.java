package com.classos.platform.backup;

import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.UUID;

import org.springframework.context.annotation.Profile;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.classos.audit.AuditAction;
import com.classos.audit.AuditService;
import com.classos.common.auth.AuthenticatedUser;
import com.classos.common.error.ApiException;
import com.classos.common.error.ErrorCode;
import com.classos.platform.provisioning.WorkerHeartbeatMapper;

/** Phần API của sao lưu: chỉ xem và gửi yêu cầu, không chạy gì và không đọc tệp. */
@Service
@Profile("!migrate-platform")
class BackupService {

	private static final int MAX_PAGE_SIZE = 100;
	private static final Duration STALE_AFTER = Duration.ofHours(24);
	private static final Duration WORKER_TIMEOUT = Duration.ofMinutes(2);

	private final BackupMapper mapper;
	private final WorkerHeartbeatMapper heartbeats;
	private final AuditService audit;
	private final Clock clock;

	BackupService(BackupMapper mapper, WorkerHeartbeatMapper heartbeats, AuditService audit, Clock clock) {
		this.mapper = mapper;
		this.heartbeats = heartbeats;
		this.audit = audit;
		this.clock = clock;
	}

	@Transactional(readOnly = true, transactionManager = "platformTransactionManager")
	BackupResponses.Overview overview(int page, int size) {
		if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "Tham số phân trang không hợp lệ: page >= 0 và 1 <= size <= " + MAX_PAGE_SIZE + ".");
		}
		OffsetDateTime now = OffsetDateTime.now(clock);
		OffsetDateTime lastSuccess = mapper.lastSuccessAt();
		boolean workerAlive = heartbeats.find(WorkerHeartbeatMapper.PROVISION_WORKER)
				.map(beat -> beat.lastSeenAt.isAfter(now.minus(WORKER_TIMEOUT))).orElse(false);
		return new BackupResponses.Overview(mapper.list(size, (long) page * size).stream().map(BackupService::response).toList(), page, size,
				mapper.count(), lastSuccess, lastSuccess == null || lastSuccess.isBefore(now.minus(STALE_AFTER)), workerAlive);
	}

	@Transactional(transactionManager = "platformTransactionManager")
	BackupResponses.Run request() {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		UUID actor = authentication != null && authentication.getPrincipal() instanceof AuthenticatedUser user ? user.userId() : null;
		UUID id = mapper.request(actor);
		if (id == null) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Đang có một yêu cầu sao lưu chờ hoặc chạy. Hãy đợi xong.");
		}
		audit.record(AuditAction.BACKUP_REQUESTED, id, null, null, "REQUESTED", null);
		return response(mapper.findById(id));
	}

	private static BackupResponses.Run response(BackupRun run) {
		return new BackupResponses.Run(run.id, run.source, run.status, run.requestedByName, run.requestedAt, run.startedAt, run.finishedAt,
				run.fileName, run.sizeBytes, run.errorCode, run.restoreCheckedAt);
	}

}
