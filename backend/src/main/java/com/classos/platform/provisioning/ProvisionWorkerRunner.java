package com.classos.platform.provisioning;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import jakarta.annotation.PreDestroy;

/**
 * Tiến trình worker (profile {@code provision-worker}): lặp nhận job tạo schema. Chạy riêng khỏi API vì cần credential DDL.
 * Với {@code classos.provisioning.run-once=true} thì xử lý hết các job đang chờ rồi thoát.
 */
@Component
@Profile("provision-worker")
class ProvisionWorkerRunner implements CommandLineRunner {

	private static final Logger log = LoggerFactory.getLogger(ProvisionWorkerRunner.class);

	private final TenantProvisioningService service;
	private final ProvisioningProperties properties;
	private volatile boolean running = true;

	ProvisionWorkerRunner(TenantProvisioningService service, ProvisioningProperties properties) {
		this.service = service;
		this.properties = properties;
	}

	@Override
	public void run(String... args) throws InterruptedException {
		log.info("Worker tạo schema bắt đầu (run-once={}, poll={})", properties.runOnce(), properties.pollInterval());
		int processed = 0;
		while (running) {
			boolean worked;
			try {
				worked = service.processNext();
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

	@PreDestroy
	void stop() {
		running = false;
	}

}
