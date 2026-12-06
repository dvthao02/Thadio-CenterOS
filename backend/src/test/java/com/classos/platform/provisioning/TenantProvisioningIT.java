package com.classos.platform.provisioning;

import static com.classos.support.ProvisioningTestSupport.count;
import static com.classos.support.ProvisioningTestSupport.latestJobAttempts;
import static com.classos.support.ProvisioningTestSupport.latestJobError;
import static com.classos.support.ProvisioningTestSupport.latestJobStatus;
import static com.classos.support.ProvisioningTestSupport.schemaExists;
import static com.classos.support.ProvisioningTestSupport.schemaOf;
import static com.classos.support.ProvisioningTestSupport.tenantStatus;
import static org.assertj.core.api.Assertions.assertThat;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.classos.identity.account.UserService;
import com.classos.identity.membership.MembershipService;
import com.classos.platform.tenant.CreateTenantRequest;
import com.classos.platform.tenant.TenantDetailResponse;
import com.classos.platform.tenant.TenantRegistrationService;
import com.classos.support.AbstractIntegrationTest;
import com.classos.support.TestPostgres;

/** Tạo schema tenant bằng PostgreSQL thật: luồng thành công, DB-001 (trùng/đồng thời), nhận job, cách ly giữa tenant. */
class TenantProvisioningIT extends AbstractIntegrationTest {

	@Autowired
	private TenantProvisioningService service;

	@Autowired
	private TenantSchemaProvisioner provisioner;

	@Autowired
	private TenantRegistrationService registration;

	@Autowired
	private UserService userService;

	@Autowired
	private MembershipService membershipService;

	private UUID ownerId;

	@BeforeEach
	void setUp() throws SQLException {
		TestPostgres.clearIdentity();
		TestPostgres.clearTenants();
		ownerId = userService.createUser("chu@example.com", null, "Chủ", "mat-khau-123").getId();
	}

	@Test
	@DisplayName("Tạo tổ chức rồi chạy worker: schema thật, migration xong, đúng 1 chi nhánh mặc định, tenant ACTIVE, có audit")
	void shouldProvisionTenantEndToEnd() throws SQLException {
		UUID id = createTenant("lop-toan");
		assertThat(tenantStatus(id)).isEqualTo("PROVISIONING");
		assertThat(latestJobStatus(id)).isEqualTo("PENDING");
		assertThat(membershipService.listMine(ownerId)).isEmpty();

		assertThat(service.processNext()).isTrue();

		String schema = schemaOf(id);
		assertThat(tenantStatus(id)).isEqualTo("ACTIVE");
		assertThat(latestJobStatus(id)).isEqualTo("SUCCEEDED");
		assertThat(latestJobAttempts(id)).isEqualTo(1);
		assertThat(latestJobError(id)).isNull();
		assertThat(schemaExists(schema)).isTrue();
		assertThat(TestPostgres.scalar("SELECT r.rolname FROM pg_namespace n JOIN pg_roles r ON r.oid = n.nspowner WHERE n.nspname = ?", schema))
				.isEqualTo("classos_migration");
		assertThat(count(schema, "flyway_schema_history")).isEqualTo(com.classos.support.ProvisioningTestSupport.tenantMigrationCount());
		assertThat(TestPostgres.scalar("SELECT max(version) FROM \"" + schema + "\".flyway_schema_history WHERE success")).isEqualTo(String.format("%03d", com.classos.support.ProvisioningTestSupport.tenantMigrationCount()));
		assertThat(count(schema, "branches")).isEqualTo(1);
		assertThat(TestPostgres.scalar("SELECT name FROM \"" + schema + "\".branches WHERE is_default")).isEqualTo("Chi nhánh chính");
		// Chủ giờ vào được tổ chức (membership chỉ tính khi tenant ACTIVE).
		assertThat(membershipService.listMine(ownerId)).hasSize(1);
		assertThat(TestPostgres.scalar("SELECT new_value FROM platform.audit_events WHERE action = 'tenant.provisioned' AND target_id = ?", id))
				.isEqualTo("ACTIVE");
		assertThat(TestPostgres.scalar("SELECT actor_user_id FROM platform.audit_events WHERE action = 'tenant.provisioned' AND target_id = ?", id))
				.isNull();
		assertThat(TestPostgres.scalar("SELECT trace_id FROM platform.audit_events WHERE action = 'tenant.provisioned' AND target_id = ?", id))
				.isNotNull();
	}

	@Test
	@DisplayName("Không có việc thì trả false và không làm gì")
	void shouldDoNothingWhenNoJobs() {
		assertThat(service.processNext()).isFalse();
	}

	@Test
	@DisplayName("Chạy lại sau khi đã xong không sinh job mới, schema, lịch sử Flyway hay chi nhánh trùng")
	void shouldBeIdempotentWhenRunAgain() throws SQLException {
		UUID id = createTenant("lop-ly");
		service.processNext();
		String schema = schemaOf(id);

		assertThat(service.processNext()).isFalse();
		provisioner.provision(id, schema);
		provisioner.provision(id, schema);

		assertThat(count(schema, "flyway_schema_history")).isEqualTo(com.classos.support.ProvisioningTestSupport.tenantMigrationCount());
		assertThat(count(schema, "branches")).isEqualTo(1);
		assertThat(count("platform", "provision_jobs")).isEqualTo(1);
		assertThat(tenantStatus(id)).isEqualTo("ACTIVE");
	}

	// ---------- DB-001: trùng và đồng thời ----------

	@Test
	@DisplayName("DB-001: hai worker cùng lúc trên một tổ chức: đúng một worker nhận được job, chỉ một schema và một chi nhánh")
	void shouldLetOnlyOneWorkerClaimTheJob() throws Exception {
		for (int round = 0; round < 3; round++) {
			TestPostgres.clearTenants();
			UUID id = createTenantUnique("lop-dua-" + round, "chu" + round + "@example.com");

			List<Boolean> results = race(() -> service.processNext(), () -> service.processNext());

			assertThat(results).as("vòng %d", round).containsExactlyInAnyOrder(true, false);
			String schema = schemaOf(id);
			assertThat(count(schema, "branches")).as("vòng %d", round).isEqualTo(1);
			assertThat(count(schema, "flyway_schema_history")).isEqualTo(com.classos.support.ProvisioningTestSupport.tenantMigrationCount());
			assertThat(tenantStatus(id)).isEqualTo("ACTIVE");
			assertThat(latestJobAttempts(id)).isEqualTo(1);
		}
	}

	@Test
	@DisplayName("DB-001: hai lần tạo schema đồng thời cho CÙNG tenant (job quá hạn bị nhận lại khi worker cũ còn chạy) vẫn an toàn")
	void shouldSerializeConcurrentProvisioningOfSameTenant() throws Exception {
		for (int round = 0; round < 3; round++) {
			TestPostgres.clearTenants();
			UUID id = createTenantUnique("lop-song-" + round, "song" + round + "@example.com");
			String schema = schemaOf(id);

			race(() -> {
				provisioner.provision(id, schema);
				return true;
			}, () -> {
				provisioner.provision(id, schema);
				return true;
			});

			assertThat(count(schema, "branches")).as("vòng %d", round).isEqualTo(1);
			assertThat(count(schema, "flyway_schema_history")).as("vòng %d", round).isEqualTo(com.classos.support.ProvisioningTestSupport.tenantMigrationCount());
		}
	}

	@Test
	@DisplayName("Nhiều job, nhiều worker: mọi tổ chức ACTIVE đúng một lần, không job nào bị nhận hai lần")
	void shouldProcessManyJobsAcrossWorkersExactlyOnce() throws Exception {
		List<UUID> ids = new ArrayList<>();
		for (int i = 0; i < 6; i++) {
			ids.add(createTenantUnique("lop-nhieu-" + i, "nhieu" + i + "@example.com"));
		}
		ExecutorService pool = Executors.newFixedThreadPool(4);
		AtomicInteger processed = new AtomicInteger();
		try {
			List<Future<?>> futures = new ArrayList<>();
			for (int w = 0; w < 4; w++) {
				futures.add(pool.submit(() -> {
					while (service.processNext()) {
						processed.incrementAndGet();
					}
				}));
			}
			for (Future<?> future : futures) {
				future.get();
			}
		}
		finally {
			pool.shutdownNow();
		}

		assertThat(processed.get()).isEqualTo(6);
		for (UUID id : ids) {
			assertThat(tenantStatus(id)).isEqualTo("ACTIVE");
			assertThat(latestJobAttempts(id)).isEqualTo(1);
			assertThat(count(schemaOf(id), "branches")).isEqualTo(1);
		}
	}

	@Test
	@DisplayName("Job đang bị worker khác khóa thì bỏ qua và nhận job kế tiếp, không đứng chờ (SKIP LOCKED)")
	void shouldSkipJobLockedByAnotherWorkerInsteadOfWaiting() throws Exception {
		UUID first = createTenantUnique("lop-bi-khoa", "khoa@example.com");
		UUID second = createTenantUnique("lop-tiep-theo", "tiep@example.com");

		try (java.sql.Connection other = TestPostgres.connect(TestPostgres.MIGRATION_USER, TestPostgres.MIGRATION_PW)) {
			other.setAutoCommit(false);
			try (java.sql.PreparedStatement lock = other.prepareStatement(
					"SELECT id FROM platform.provision_jobs WHERE tenant_id = ? FOR UPDATE")) {
				lock.setObject(1, first);
				lock.executeQuery();
			}
			ExecutorService executor = Executors.newSingleThreadExecutor();
			try {
				Future<Boolean> claim = executor.submit(() -> service.processNext());
				// Nếu không bỏ qua dòng bị khóa, lệnh nhận job sẽ đứng chờ đến khi giao dịch kia kết thúc và quá thời hạn này.
				assertThat(claim.get(20, java.util.concurrent.TimeUnit.SECONDS)).isTrue();
			}
			finally {
				executor.shutdownNow();
				other.rollback();
			}
		}

		assertThat(tenantStatus(second)).isEqualTo("ACTIVE");
		assertThat(tenantStatus(first)).isEqualTo("PROVISIONING");
		assertThat(latestJobStatus(first)).isEqualTo("PENDING");
	}

	// ---------- Nhận job: hết hạn khóa, số lần, trạng thái tenant ----------

	@Test
	@DisplayName("Job RUNNING còn hạn khóa không bị nhận; hết hạn (worker đã chết) thì được nhận lại và hoàn tất")
	void shouldReclaimOnlyExpiredRunningJob() throws SQLException {
		UUID id = createTenant("lop-chet");
		TestPostgres.execute("UPDATE platform.provision_jobs SET status = 'RUNNING', attempts = 1, locked_until = now() + interval '1 hour' WHERE tenant_id = ?", id);

		assertThat(service.processNext()).isFalse();
		assertThat(tenantStatus(id)).isEqualTo("PROVISIONING");

		TestPostgres.execute("UPDATE platform.provision_jobs SET locked_until = now() - interval '1 minute' WHERE tenant_id = ?", id);
		assertThat(service.processNext()).isTrue();

		assertThat(tenantStatus(id)).isEqualTo("ACTIVE");
		assertThat(latestJobStatus(id)).isEqualTo("SUCCEEDED");
		assertThat(latestJobAttempts(id)).isEqualTo(2);
	}

	@Test
	@DisplayName("Job bị nhận quá số lần cho phép: FAILED với ATTEMPTS_EXCEEDED, tenant FAILED, không tạo schema")
	void shouldFailJobWhenAttemptsExceeded() throws SQLException {
		UUID id = createTenant("lop-lap");
		TestPostgres.execute("UPDATE platform.provision_jobs SET status = 'RUNNING', attempts = 3, locked_until = now() - interval '1 minute' WHERE tenant_id = ?", id);

		assertThat(service.processNext()).isTrue();

		assertThat(latestJobStatus(id)).isEqualTo("FAILED");
		assertThat(latestJobError(id)).isEqualTo("ATTEMPTS_EXCEEDED");
		assertThat(tenantStatus(id)).isEqualTo("FAILED");
		assertThat(schemaExists(schemaOf(id))).isFalse();
	}

	@Test
	@DisplayName("Tenant không còn PROVISIONING lúc nhận job: job FAILED với TENANT_STATE_CHANGED, tenant giữ nguyên, không tạo schema")
	void shouldNotTouchTenantWhenNoLongerProvisioning() throws SQLException {
		UUID id = createTenant("lop-doi");
		TestPostgres.execute("UPDATE platform.tenants SET status = 'SUSPENDED' WHERE id = ?", id);

		assertThat(service.processNext()).isTrue();

		assertThat(latestJobStatus(id)).isEqualTo("FAILED");
		assertThat(latestJobError(id)).isEqualTo("TENANT_STATE_CHANGED");
		assertThat(tenantStatus(id)).isEqualTo("SUSPENDED");
		assertThat(schemaExists(schemaOf(id))).isFalse();
		assertThat(count("platform", "audit_events WHERE action = 'tenant.provisioning_failed'")).isZero();
	}

	// ---------- Cách ly giữa các tenant ----------

	@Test
	@DisplayName("Hai tenant có schema riêng, lịch sử Flyway riêng; dữ liệu ở tenant này không xuất hiện ở tenant kia")
	void shouldKeepTenantsIsolated() throws SQLException {
		UUID a = createTenantUnique("to-chuc-a", "a@example.com");
		UUID b = createTenantUnique("to-chuc-b", "b@example.com");
		service.processNext();
		service.processNext();
		String schemaA = schemaOf(a);
		String schemaB = schemaOf(b);

		TestPostgres.execute("INSERT INTO \"" + schemaA + "\".branches (name) VALUES ('Chi nhánh phụ của A')");

		assertThat(schemaA).isNotEqualTo(schemaB);
		assertThat(count(schemaA, "branches")).isEqualTo(2);
		assertThat(count(schemaB, "branches")).isEqualTo(1);
		assertThat(count(schemaA, "flyway_schema_history")).isEqualTo(com.classos.support.ProvisioningTestSupport.tenantMigrationCount());
		assertThat(count(schemaB, "flyway_schema_history")).isEqualTo(com.classos.support.ProvisioningTestSupport.tenantMigrationCount());
	}

	@Test
	@DisplayName("Mỗi tổ chức chỉ có đúng một chi nhánh mặc định: thêm chi nhánh mặc định thứ hai bị DB từ chối")
	void shouldRejectSecondDefaultBranch() throws SQLException {
		UUID id = createTenant("lop-mac-dinh");
		service.processNext();
		String schema = schemaOf(id);

		org.assertj.core.api.Assertions.assertThatThrownBy(
				() -> TestPostgres.execute("INSERT INTO \"" + schema + "\".branches (name, is_default) VALUES ('Khác', true)"))
				.hasMessageContaining("uq_branches_single_default");
	}

	// ---------- Tiện ích ----------

	private UUID createTenant(String slug) {
		return registration.create(new CreateTenantRequest(slug, "Tổ chức " + slug, "chu@example.com")).id();
	}

	private UUID createTenantUnique(String slug, String ownerEmail) {
		userService.createUser(ownerEmail, null, "Chủ " + slug, "mat-khau-123");
		TenantDetailResponse created = registration.create(new CreateTenantRequest(slug, "Tổ chức " + slug, ownerEmail));
		return created.id();
	}

	private static <T> List<T> race(Callable<T> a, Callable<T> b) throws Exception {
		ExecutorService executor = Executors.newFixedThreadPool(2);
		try {
			CountDownLatch ready = new CountDownLatch(2);
			CountDownLatch go = new CountDownLatch(1);
			Future<T> fa = executor.submit(() -> {
				ready.countDown();
				go.await();
				return a.call();
			});
			Future<T> fb = executor.submit(() -> {
				ready.countDown();
				go.await();
				return b.call();
			});
			ready.await();
			go.countDown();
			return List.of(fa.get(), fb.get());
		}
		finally {
			executor.shutdownNow();
		}
	}

}
