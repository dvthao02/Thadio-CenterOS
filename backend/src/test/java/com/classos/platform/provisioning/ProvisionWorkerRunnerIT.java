package com.classos.platform.provisioning;

import static com.classos.support.ProvisioningTestSupport.count;
import static com.classos.support.ProvisioningTestSupport.latestJobStatus;
import static com.classos.support.ProvisioningTestSupport.schemaExists;
import static com.classos.support.ProvisioningTestSupport.schemaOf;
import static com.classos.support.ProvisioningTestSupport.tenantStatus;
import static org.assertj.core.api.Assertions.assertThat;

import java.sql.SQLException;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

import com.classos.ClassOsApplication;
import com.classos.support.RbacFixtures;
import com.classos.support.TestPostgres;

/** Profile provision-worker là tiến trình riêng, không web: chạy một lần (run-once) thì xử lý hết job rồi thoát. */
class ProvisionWorkerRunnerIT {

	@BeforeEach
	void clear() throws SQLException {
		TestPostgres.clearIdentity();
		TestPostgres.clearTenants();
	}

	@Test
	@DisplayName("Worker run-once xử lý mọi job đang chờ rồi thoát; không dựng web server")
	void shouldProcessAllPendingJobsThenExit() throws SQLException {
		UUID a = pendingTenant("lop-w1");
		UUID b = pendingTenant("lop-w2");

		try (ConfigurableApplicationContext context = run("--classos.provisioning.run-once=true")) {
			assertThat(context).isNotInstanceOf(org.springframework.web.context.WebApplicationContext.class);
		}

		for (UUID id : new UUID[] { a, b }) {
			assertThat(tenantStatus(id)).isEqualTo("ACTIVE");
			assertThat(latestJobStatus(id)).isEqualTo("SUCCEEDED");
			assertThat(count(schemaOf(id), "branches")).isEqualTo(1);
			assertThat(TestPostgres.scalar("SELECT version FROM platform.tenant_schema_states WHERE tenant_id = ?", id))
					.isEqualTo(com.classos.support.ProvisioningTestSupport.latestTenantVersion());
		}
		assertThat(TestPostgres.scalar("SELECT name FROM platform.worker_heartbeats")).isEqualTo("provision-worker");
	}

	@Test
	@DisplayName("Tiến trình API thường KHÔNG có bean worker/DDL: không bật provisioning thì không có credential DDL trong tiến trình")
	void shouldNotLoadWorkerBeansInPlainApiProcess() {
		SpringApplication application = new SpringApplicationBuilder(ClassOsApplication.class)
				.web(org.springframework.boot.WebApplicationType.NONE)
				.build();
		try (ConfigurableApplicationContext context = application.run(
				"--classos.db.platform.jdbc-url=" + TestPostgres.jdbcUrl(),
				"--classos.db.platform.username=" + TestPostgres.PLATFORM_USER,
				"--classos.db.platform.password=" + TestPostgres.PLATFORM_PW,
				"--classos.db.tenant.jdbc-url=" + TestPostgres.jdbcUrl(),
				"--classos.db.tenant.username=" + TestPostgres.TENANT_USER,
				"--classos.db.tenant.password=" + TestPostgres.TENANT_PW)) {
			assertThat(context.getBeanNamesForType(TenantProvisioningService.class)).isEmpty();
			assertThat(context.getBeanNamesForType(ProvisionWorkerRunner.class)).isEmpty();
		}
	}

	private UUID pendingTenant(String slug) throws SQLException {
		UUID id = RbacFixtures.createTenant(slug, "PROVISIONING");
		TestPostgres.execute("INSERT INTO platform.provision_jobs (tenant_id, status) VALUES (?, 'PENDING')", id);
		assertThat(schemaExists(schemaOf(id))).isFalse();
		return id;
	}

	private static ConfigurableApplicationContext run(String... extraArgs) {
		SpringApplication application = new SpringApplicationBuilder(ClassOsApplication.class)
				.profiles("provision-worker")
				.build();
		java.util.List<String> args = new java.util.ArrayList<>(java.util.List.of(
				"--classos.db.platform.jdbc-url=" + TestPostgres.jdbcUrl(),
				"--classos.db.platform.username=" + TestPostgres.PLATFORM_USER,
				"--classos.db.platform.password=" + TestPostgres.PLATFORM_PW,
				"--classos.db.url=" + TestPostgres.jdbcUrl(),
				"--classos.db.migration-user=" + TestPostgres.MIGRATION_USER,
				"--classos.db.migration-password=" + TestPostgres.MIGRATION_PW));
		args.addAll(java.util.List.of(extraArgs));
		return application.run(args.toArray(String[]::new));
	}

}
