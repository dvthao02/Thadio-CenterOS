package com.classos.platform.migration;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.output.MigrateResult;

/**
 * Chạy migration của schema {@code platform} bằng Flyway Java API.
 *
 * <p>Phải dùng credential của role migration (có DDL). API runtime không bao giờ gọi lớp này
 * với credential runtime (AGENTS.md §4, §6.3).
 */
public final class PlatformMigrator {

	public static final String SCHEMA = "platform";
	public static final String LOCATION = "classpath:db/migration/platform";

	private PlatformMigrator() {
	}

	public static MigrateResult migrate(String jdbcUrl, String migrationUser, String migrationPassword) {
		Flyway flyway = Flyway.configure()
				.dataSource(jdbcUrl, migrationUser, migrationPassword)
				.schemas(SCHEMA)
				.defaultSchema(SCHEMA)
				.locations(LOCATION)
				.validateOnMigrate(true)
				// Không bao giờ cho phép xóa sạch schema qua Flyway (AGENTS.md §6.4).
				.cleanDisabled(true)
				.load();
		return flyway.migrate();
	}

}
