package com.classos.platform.migration;

import static org.assertj.core.api.Assertions.assertThat;

import javax.sql.DataSource;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

import com.classos.ClassOsApplication;
import com.classos.tenancy.registry.TenantMapper;
import com.classos.platform.tenant.TenantService;
import com.classos.support.TestPostgres;

/**
 * Tiến trình migration (profile migrate-platform) phải khởi động được chỉ với credential migration
 * và không dựng DataSource/MyBatis/service runtime.
 */
class PlatformMigrationRunnerIT {

	@Test
	@DisplayName("Profile migrate-platform chạy migration và không nạp bean runtime")
	void shouldRunMigrationWithoutRuntimeBeansWhenMigrateProfileActive() {
		SpringApplication application = new SpringApplicationBuilder(ClassOsApplication.class)
				.profiles("migrate-platform")
				.build();

		try (ConfigurableApplicationContext context = application.run(
				"--classos.db.url=" + TestPostgres.jdbcUrl(),
				"--classos.db.migration-user=" + TestPostgres.MIGRATION_USER,
				"--classos.db.migration-password=" + TestPostgres.MIGRATION_PW)) {
			assertThat(context.containsBean("platformMigrationRunner")).isTrue();
			assertThat(context.getBeanNamesForType(DataSource.class)).isEmpty();
			assertThat(context.getBeanNamesForType(TenantMapper.class)).isEmpty();
			assertThat(context.getBeanNamesForType(TenantService.class)).isEmpty();
		}
	}

}
