package com.classos.platform.migration;

import org.flywaydb.core.api.output.MigrateResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * Chạy một lần rồi thoát, chỉ khi bật profile {@code migrate-platform}.
 * Ứng dụng chạy bình thường không tự migrate.
 */
@Component
@Profile("migrate-platform")
class PlatformMigrationRunner implements CommandLineRunner {

	private static final Logger log = LoggerFactory.getLogger(PlatformMigrationRunner.class);

	private final String jdbcUrl;
	private final String migrationUser;
	private final String migrationPassword;

	PlatformMigrationRunner(
			@Value("${classos.db.url}") String jdbcUrl,
			@Value("${classos.db.migration-user}") String migrationUser,
			@Value("${classos.db.migration-password}") String migrationPassword) {
		this.jdbcUrl = jdbcUrl;
		this.migrationUser = migrationUser;
		this.migrationPassword = migrationPassword;
	}

	@Override
	public void run(String... args) {
		MigrateResult result = PlatformMigrator.migrate(jdbcUrl, migrationUser, migrationPassword);
		String version = result.targetSchemaVersion != null ? result.targetSchemaVersion : result.initialSchemaVersion;
		log.info("Migration platform hoàn tất: đã áp dụng {} migration, schema đang ở phiên bản {}",
				result.migrationsExecuted, version);
	}

}
