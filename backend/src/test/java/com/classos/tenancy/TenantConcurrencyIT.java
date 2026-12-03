package com.classos.tenancy;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.SQLException;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadLocalRandom;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.test.context.TestPropertySource;

import com.classos.management.probe.TenantProbeService;
import com.classos.support.AbstractTenantIT;
import com.classos.support.TestPostgres;
import com.zaxxer.hikari.HikariDataSource;

/** Nhiều luồng xen kẽ hai tenant trên pool nhỏ (các connection bị dùng lại liên tục): không lần nào đọc nhầm dữ liệu. */
@TestPropertySource(properties = "classos.db.tenant.maximum-pool-size=3")
class TenantConcurrencyIT extends AbstractTenantIT {

	private static final int THREADS = 8;
	private static final int ITERATIONS = 60;

	@Autowired
	private TenantExecutor executor;

	@Autowired
	private TenantProbeService probe;

	@Autowired
	@Qualifier("tenantDataSource")
	private HikariDataSource tenantDataSource;

	private ProvisionedTenant a;
	private ProvisionedTenant b;

	@BeforeEach
	void setUp() throws SQLException {
		TestPostgres.clearIdentity();
		TestPostgres.clearTenants();
		a = provisionTenant("to-chuc-a", "chu.a@example.com");
		b = provisionTenant("to-chuc-b", "chu.b@example.com");
		insertBranch(a, SAME_ID, "Cơ sở của A");
		insertBranch(b, SAME_ID, "Cơ sở của B");
	}

	@Test
	@DisplayName("8 luồng × 60 vòng xen kẽ A/B (cùng UUID dòng dữ liệu), có xen rollback: luôn đọc đúng dữ liệu của tenant mình")
	void shouldNeverReadOtherTenantsDataUnderConcurrency() throws Exception {
		List<String> problems = new CopyOnWriteArrayList<>();
		ExecutorService pool = Executors.newFixedThreadPool(THREADS);
		CountDownLatch start = new CountDownLatch(1);
		try {
			List<Future<?>> futures = new java.util.ArrayList<>();
			for (int t = 0; t < THREADS; t++) {
				futures.add(pool.submit(() -> {
					start.await();
					for (int i = 0; i < ITERATIONS; i++) {
						boolean useA = ThreadLocalRandom.current().nextBoolean();
						ProvisionedTenant tenant = useA ? a : b;
						String expected = useA ? "Cơ sở của A" : "Cơ sở của B";
						boolean failOnPurpose = i % 7 == 0;
						try {
							String seen = executor.call(tenant.id(), () -> {
								if (failOnPurpose) {
									probe.insertThenFail(UUID.randomUUID(), "ghi dở");
								}
								return probe.branchName(SAME_ID).orElse("<không thấy>");
							});
							if (!expected.equals(seen)) {
								problems.add("Mong " + expected + " nhưng thấy " + seen);
							}
						}
						catch (IllegalStateException expectedFailure) {
							if (!failOnPurpose) {
								problems.add("Lỗi ngoài dự kiến: " + expectedFailure);
							}
						}
					}
					return null;
				}));
			}
			start.countDown();
			for (Future<?> future : futures) {
				future.get();
			}
		}
		finally {
			pool.shutdownNow();
		}

		assertThat(problems).isEmpty();
		assertThat(tenantDataSource.getHikariPoolMXBean().getActiveConnections()).isZero();
		// Không còn dòng "ghi dở" nào trong cả hai tenant.
		assertThat(rows(a, "name = 'ghi dở'")).isZero();
		assertThat(rows(b, "name = 'ghi dở'")).isZero();
	}

	private static long rows(ProvisionedTenant tenant, String where) throws SQLException {
		return ((Number) TestPostgres.scalar("SELECT count(*) FROM \"" + tenant.schema() + "\".branches WHERE " + where)).longValue();
	}

}
