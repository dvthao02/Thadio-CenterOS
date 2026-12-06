package com.classos.platform.provisioning;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/** Chạy một lần rồi thoát khi bật profile {@code migrate-tenants}; ném lỗi (mã thoát 1) nếu còn tổ chức thất bại. */
@Component
@Profile("migrate-tenants")
class MigrateTenantsRunner implements CommandLineRunner {

	private final TenantMigrationService service;

	MigrateTenantsRunner(TenantMigrationService service) {
		this.service = service;
	}

	@Override
	public void run(String... args) {
		TenantMigrationService.Report report = service.migrateAllActive();
		if (!report.isSuccessful()) {
			throw new IllegalStateException("Có " + report.failed().size() + " tổ chức migration thất bại: " + report.failed());
		}
	}

}
