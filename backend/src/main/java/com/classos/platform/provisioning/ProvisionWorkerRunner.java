package com.classos.platform.provisioning;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import jakarta.annotation.PreDestroy;

/**
 * Tiến trình worker (profile {@code provision-worker}): lặp nhận job tạo schema. Chạy riêng khỏi API vì cần credential DDL.
 * Khi khởi động, ghi lại phiên bản schema của các tổ chức; sau mỗi vòng ghi nhịp sống để trang System Health biết worker còn chạy.
 * Với {@code classos.provisioning.run-once=true} thì xử lý hết các job đang chờ rồi thoát.
 */
@Component
@Profile("provision-worker")
class ProvisionWorkerRunner implements CommandLineRunner {

	private static final Logger log = LoggerFactory.getLogger(ProvisionWorkerRunner.class);

	private final TenantProvisioningService service;
	private final TenantMigrationService migrationService;
	private final WorkerHeartbeatMapper heartbeats;
	private final ProvisioningProperties properties;
	private final Clock clock;
	private final List<WorkerTask> tasks;
	private volatile boolean running = true;

	ProvisionWorkerRunner(TenantProvisioningService service, TenantMigrationService migrationService,
			WorkerHeartbeatMapper heartbeats, ProvisioningProperties properties, Clock clock, List<WorkerTask> tasks) {
		this.service = service;
		this.migrationService = migrationService;
		this.heartbeats = heartbeats;
		this.properties = properties;
		this.clock = clock;
		this.tasks = tasks;
	}

	@Override
	public void run(String... args) throws InterruptedException {
		log.info("Worker tạo schema bắt đầu (run-once={}, poll={})", properties.runOnce(), properties.pollInterval());
		// Phần theo dõi không được phép làm worker ngừng nhận việc.
		attempt("ghi nhận khởi động", () -> heartbeats.recordStart(WorkerHeartbeatMapper.PROVISION_WORKER, OffsetDateTime.now(clock)));
		attempt("đọc phiên bản schema", migrationService::recordCurrentVersions);
		int processed = 0;
		while (running) {
			beat();
			boolean worked;
			try {
				worked = service.processNext() || runTask();
			}
			catch (RuntimeException ex) {
				// Mất kết nối DB hoặc lỗi hạ tầng: ở chế độ chạy mãi thì ghi log rồi thử lại sau; chạy một lần thì báo lỗi ra ngoài.
				if (properties.runOnce()) {
					throw ex;
				}
				log.error("Lỗi khi xử lý job, sẽ thử lại sau", ex);
				worked = false;
			}
			if (worked) {
				processed++;
				continue;
			}
			if (properties.runOnce()) {
				break;
			}
			Thread.sleep(properties.pollInterval().toMillis());
		}
		log.info("Worker tạo schema kết thúc, đã xử lý {} job", processed);
	}

	private void beat() {
		attempt("ghi nhịp sống", () -> heartbeats.beat(WorkerHeartbeatMapper.PROVISION_WORKER, OffsetDateTime.now(clock)));
	}

	private boolean runTask() {
		return tasks.stream().anyMatch(task -> task.runNext(this::beat));
	}

	private void attempt(String what, Runnable action) {
		try {
			action.run();
		}
		catch (RuntimeException ex) {
			log.warn("Worker không {} được", what, ex);
		}
	}

	@PreDestroy
	void stop() {
		running = false;
	}

}
