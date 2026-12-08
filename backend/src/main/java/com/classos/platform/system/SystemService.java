package com.classos.platform.system;

import java.io.File;
import java.lang.management.ManagementFactory;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.classos.common.error.ApiException;
import com.classos.common.error.ErrorCode;
import com.classos.common.web.PageResponse;
import com.classos.common.web.RequestMetrics;
import com.classos.platform.backup.BackupMapper;
import com.classos.platform.diagnostics.AppVersion;
import com.classos.platform.diagnostics.ErrorMapper;
import com.classos.platform.provisioning.TenantSchemaCatalog;
import com.classos.platform.provisioning.WorkerHeartbeatMapper;
import com.zaxxer.hikari.HikariDataSource;
import com.zaxxer.hikari.HikariPoolMXBean;

@Service
@Profile("!migrate-platform")
class SystemService {

	private static final int MAX_PAGE_SIZE = 100;
	// Worker ghi nhịp sống mỗi vòng (mặc định 5 giây); im lặng lâu hơn mức này coi như đã dừng.
	private static final Duration WORKER_TIMEOUT = Duration.ofMinutes(2);

	private final SystemOverviewMapper mapper;
	private final WorkerHeartbeatMapper heartbeats;
	private final TenantSchemaCatalog catalog;
	private final Clock clock;
	private final RequestMetrics requestMetrics;
	private final List<HikariDataSource> dataSources;
	private final ErrorMapper errors;
	private final BackupMapper backups;
	private final AppVersion appVersion;

	SystemService(SystemOverviewMapper mapper, WorkerHeartbeatMapper heartbeats, TenantSchemaCatalog catalog, Clock clock,
			RequestMetrics requestMetrics, List<HikariDataSource> dataSources, ErrorMapper errors, BackupMapper backups, AppVersion appVersion) {
		this.requestMetrics = requestMetrics;
		this.dataSources = dataSources;
		this.errors = errors;
		this.backups = backups;
		this.appVersion = appVersion;
		this.mapper = mapper;
		this.heartbeats = heartbeats;
		this.catalog = catalog;
		this.clock = clock;
	}

	@Transactional(readOnly = true, transactionManager = "platformTransactionManager")
	SystemResponses.Health health() {
		OffsetDateTime aliveSince = OffsetDateTime.now(clock).minus(WORKER_TIMEOUT);
		SystemResponses.Worker worker = heartbeats.find(WorkerHeartbeatMapper.PROVISION_WORKER)
				.map(beat -> new SystemResponses.Worker(beat.startedAt, beat.lastSeenAt, beat.lastSeenAt.isAfter(aliveSince)))
				.orElse(null);
		return new SystemResponses.Health(worker, mapper.countJobs(), server(), requestMetrics.snapshot(),
				dataSources.stream().map(SystemService::pool).toList(), errors.countOpen(), backups.lastSuccessAt());
	}

	private SystemResponses.Server server() {
		Runtime runtime = Runtime.getRuntime();
		File disk = new File(".").getAbsoluteFile();
		OffsetDateTime startedAt = OffsetDateTime.ofInstant(
				Instant.ofEpochMilli(ManagementFactory.getRuntimeMXBean().getStartTime()), ZoneOffset.UTC);
		return new SystemResponses.Server(appVersion.value(), startedAt, runtime.totalMemory() - runtime.freeMemory(), runtime.maxMemory(),
				disk.getUsableSpace(), disk.getTotalSpace());
	}

	private static SystemResponses.Pool pool(HikariDataSource dataSource) {
		// Pool chỉ khởi tạo ở lần mượn kết nối đầu tiên.
		HikariPoolMXBean state = dataSource.getHikariPoolMXBean();
		return state == null ? new SystemResponses.Pool(dataSource.getPoolName(), 0, 0, dataSource.getMaximumPoolSize(), 0)
				: new SystemResponses.Pool(dataSource.getPoolName(), state.getActiveConnections(), state.getIdleConnections(),
						dataSource.getMaximumPoolSize(), state.getThreadsAwaitingConnection());
	}

	@Transactional(readOnly = true, transactionManager = "platformTransactionManager")
	PageResponse<ProvisionJobRow> jobs(int page, int size) {
		checkPage(page, size);
		return new PageResponse<>(mapper.latestJobs(size, (long) page * size), page, size, mapper.countLatestJobs());
	}

	@Transactional(readOnly = true, transactionManager = "platformTransactionManager")
	SystemResponses.Schemas schemas(int page, int size) {
		checkPage(page, size);
		String latest = catalog.latestVersion();
		SchemaCounts counts = mapper.countSchemas(latest);
		return new SystemResponses.Schemas(latest, counts.problems,
				new PageResponse<>(mapper.schemas(latest, size, (long) page * size), page, size, counts.total));
	}

	private static void checkPage(int page, int size) {
		if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED,
					"Tham số phân trang không hợp lệ: page >= 0 và 1 <= size <= " + MAX_PAGE_SIZE + ".");
		}
	}

}
