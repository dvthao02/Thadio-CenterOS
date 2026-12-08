package com.classos.platform;

import static com.classos.support.ProvisioningTestSupport.latestTenantVersion;
import static org.assertj.core.api.Assertions.assertThat;

import java.sql.SQLException;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;

import com.classos.identity.account.UserService;
import com.classos.platform.provisioning.TenantMigrationService;
import com.classos.support.AbstractTenantIT;
import com.classos.support.RbacFixtures;
import com.classos.support.TestHttpClient;
import com.classos.support.TestHttpClient.Response;
import com.classos.support.TestPostgres;

/** PA-07: System Health, phiên bản database của từng tổ chức và việc chặn mở lại tổ chức chưa đúng phiên bản. */
class SystemHealthIT extends AbstractTenantIT {

	private static final String PASSWORD = "mat-khau-dung-123";
	private static final String SYSTEM = "/api/v1/platform/system";
	private static final String TENANTS = "/api/v1/platform/tenants";

	@Value("${local.server.port}")
	private int port;

	@Autowired
	private UserService userService;

	@Autowired
	private TenantMigrationService migrationService;

	@BeforeEach
	void setUp() throws SQLException {
		TestPostgres.clearIdentity();
		TestPostgres.clearTenants();
		RbacFixtures.grantPlatformAdmin(userService.createUser("admin@example.com", null, "Quản trị", PASSWORD).getId());
		userService.createUser("khac@example.com", null, "Người khác", PASSWORD);
	}

	@Test
	@DisplayName("Chưa đăng nhập 401, tài khoản thường 403")
	void shouldRequirePlatformPermission() throws Exception {
		TestHttpClient anonymous = new TestHttpClient(port);
		TestHttpClient other = loggedIn("khac@example.com");

		for (String path : List.of("/health", "/jobs", "/databases")) {
			assertThat(anonymous.get(SYSTEM + path).status()).as(path).isEqualTo(401);
			assertThat(other.get(SYSTEM + path).status()).as(path).isEqualTo(403);
		}
	}

	@Test
	@DisplayName("Worker: chưa từng chạy là null; nhịp gần đây là còn sống; im lặng quá 2 phút là đã dừng")
	void shouldReportWorkerLiveness() throws Exception {
		TestHttpClient admin = loggedIn("admin@example.com");

		assertThat(admin.get(SYSTEM + "/health").<Object>json("$.worker")).isNull();

		TestPostgres.execute("INSERT INTO platform.worker_heartbeats (name, started_at, last_seen_at) VALUES ('provision-worker', now(), now())");
		assertThat(admin.get(SYSTEM + "/health").<Boolean>json("$.worker.isAlive")).isTrue();

		TestPostgres.execute("UPDATE platform.worker_heartbeats SET last_seen_at = now() - interval '3 minutes'");
		assertThat(admin.get(SYSTEM + "/health").<Boolean>json("$.worker.isAlive")).isFalse();
	}

	@Test
	@DisplayName("Việc tạo database: đếm đúng, mỗi tổ chức một dòng mới nhất, lỗi xếp trước, bỏ tổ chức lưu trữ")
	void shouldListLatestJobPerTenant() throws Exception {
		UUID done = RbacFixtures.createTenant("lop-xong", "ACTIVE");
		UUID broken = RbacFixtures.createTenant("lop-loi", "FAILED");
		UUID waiting = RbacFixtures.createTenant("lop-cho", "PROVISIONING");
		UUID archived = RbacFixtures.createTenant("lop-luu", "ARCHIVED");
		job(done, "SUCCEEDED", null, 1);
		job(broken, "SUCCEEDED", null, 5);
		job(broken, "FAILED", "MIGRATION_FAILED", 1);
		job(waiting, "PENDING", null, 1);
		job(archived, "FAILED", "UNEXPECTED", 1);
		TestHttpClient admin = loggedIn("admin@example.com");

		Response health = admin.get(SYSTEM + "/health");
		Response jobs = admin.get(SYSTEM + "/jobs");

		assertThat(health.<Integer>json("$.jobs.pending")).isEqualTo(1);
		assertThat(health.<Integer>json("$.jobs.running")).isZero();
		assertThat(health.<Integer>json("$.jobs.failed")).isEqualTo(1);
		assertThat(jobs.<Integer>json("$.totalItems")).isEqualTo(3);
		assertThat(jobs.<List<String>>json("$.items[*].slug")).containsExactly("lop-loi", "lop-cho", "lop-xong");
		assertThat(jobs.<String>json("$.items[0].errorCode")).isEqualTo("MIGRATION_FAILED");
		assertThat(admin.get(SYSTEM + "/jobs?size=101").status()).isEqualTo(400);
	}

	@Test
	@DisplayName("Phiên bản database: đúng, lệch, lỗi, chưa rõ; có vấn đề xếp trước; không lộ tên schema")
	void shouldReportSchemaStates() throws Exception {
		ProvisionedTenant current = provisionTenant("lop-dung", "chu.a@example.com");
		UUID behind = RbacFixtures.createTenant("lop-cu", "SUSPENDED");
		TestPostgres.execute("UPDATE platform.tenant_schema_states SET version = '001' WHERE tenant_id = ?", behind);
		UUID failed = RbacFixtures.createTenant("lop-hong", "ACTIVE");
		TestPostgres.execute("UPDATE platform.tenant_schema_states SET error_code = 'MIGRATION_FAILED' WHERE tenant_id = ?", failed);
		UUID unknown = RbacFixtures.createTenant("lop-chua-ro", "ACTIVE");
		TestPostgres.execute("DELETE FROM platform.tenant_schema_states WHERE tenant_id = ?", unknown);
		RbacFixtures.createTenant("lop-luu", "ARCHIVED");
		TestHttpClient admin = loggedIn("admin@example.com");

		Response schemas = admin.get(SYSTEM + "/databases");

		assertThat(schemas.<String>json("$.latestVersion")).isEqualTo(latestTenantVersion());
		assertThat(schemas.<Integer>json("$.problemCount")).isEqualTo(3);
		assertThat(schemas.<Integer>json("$.tenants.totalItems")).isEqualTo(4);
		assertThat(schemas.<List<String>>json("$.tenants.items[*].state")).containsExactly("ERROR", "UNKNOWN", "MISMATCH", "CURRENT")
				.hasSize(4);
		assertThat(schemas.<List<String>>json("$.tenants.items[?(@.state == 'CURRENT')].slug")).containsExactly("lop-dung");
		assertThat(schemas.body()).doesNotContain(current.schema());
	}

	@Test
	@DisplayName("Tổ chức tạm khóa có database lệch phiên bản không mở lại được; cập nhật database xong thì mở được")
	void shouldBlockReactivationUntilSchemaIsCurrent() throws Exception {
		ProvisionedTenant tenant = provisionTenant("lop-khoa", "chu.a@example.com");
		TestHttpClient admin = loggedIn("admin@example.com");
		assertThat(admin.post(TENANTS + "/" + tenant.id() + "/suspend", reason()).status()).isEqualTo(200);
		TestPostgres.execute("UPDATE platform.tenant_schema_states SET version = '001' WHERE tenant_id = ?", tenant.id());

		Response blocked = admin.post(TENANTS + "/" + tenant.id() + "/reactivate", reason());

		assertThat(blocked.status()).isEqualTo(409);
		assertThat(TestPostgres.scalar("SELECT status FROM platform.tenants WHERE id = ?", tenant.id())).isEqualTo("SUSPENDED");
		assertThat(TestPostgres.scalar("SELECT 1 FROM platform.audit_events WHERE action = 'tenant.reactivated'")).isNull();

		assertThat(migrationService.migrateAll().isSuccessful()).isTrue();
		assertThat(admin.post(TENANTS + "/" + tenant.id() + "/reactivate", reason()).status()).isEqualTo(200);
	}

	@Test
	@DisplayName("Chưa ghi nhận được phiên bản hoặc lần cập nhật gần nhất lỗi thì cũng không mở lại được")
	void shouldBlockReactivationWhenStateIsUnknownOrFailed() throws Exception {
		UUID unknown = RbacFixtures.createTenant("lop-chua-ro", "SUSPENDED");
		TestPostgres.execute("DELETE FROM platform.tenant_schema_states WHERE tenant_id = ?", unknown);
		UUID failed = RbacFixtures.createTenant("lop-hong", "SUSPENDED");
		TestPostgres.execute("UPDATE platform.tenant_schema_states SET error_code = 'VERIFICATION_FAILED' WHERE tenant_id = ?", failed);
		TestHttpClient admin = loggedIn("admin@example.com");

		assertThat(admin.post(TENANTS + "/" + unknown + "/reactivate", reason()).status()).isEqualTo(409);
		assertThat(admin.post(TENANTS + "/" + failed + "/reactivate", reason()).status()).isEqualTo(409);
		assertThat(admin.post(TENANTS + "/" + unknown + "/archive", reason()).status()).isEqualTo(200);
	}

	@Test
	@DisplayName("Đọc phiên bản khi worker khởi động: ghi đúng phiên bản, giữ lỗi cũ, schema không có thật được ghi lỗi")
	void shouldRecordCurrentVersionsWithoutClearingErrors() throws Exception {
		ProvisionedTenant fresh = provisionTenant("lop-moi", "chu.a@example.com");
		TestPostgres.execute("DELETE FROM platform.tenant_schema_states WHERE tenant_id = ?", fresh.id());
		ProvisionedTenant errored = provisionTenant("lop-loi-cu", "chu.b@example.com");
		TestPostgres.execute("UPDATE platform.tenant_schema_states SET error_code = 'VERIFICATION_FAILED' WHERE tenant_id = ?", errored.id());
		UUID fake = RbacFixtures.createTenant("lop-gia", "ACTIVE");

		migrationService.recordCurrentVersions();

		assertThat(column("version", fresh.id())).isEqualTo(latestTenantVersion());
		assertThat(column("error_code", fresh.id())).isNull();
		assertThat(column("error_code", errored.id())).isEqualTo("VERIFICATION_FAILED");
		assertThat(column("error_code", fake)).isEqualTo("SCHEMA_CONFLICT");
	}

	private static Object column(String name, UUID tenantId) throws SQLException {
		return TestPostgres.scalar("SELECT " + name + " FROM platform.tenant_schema_states WHERE tenant_id = ?", tenantId);
	}

	private static void job(UUID tenantId, String status, String errorCode, int minutesAgo) throws SQLException {
		boolean finished = status.equals("SUCCEEDED") || status.equals("FAILED");
		TestPostgres.execute("INSERT INTO platform.provision_jobs (tenant_id, status, attempts, error_code, created_at, finished_at) "
				+ "VALUES (?, ?, 1, ?, now() - make_interval(mins => ?), " + (finished ? "now()" : "NULL") + ")",
				tenantId, status, errorCode, minutesAgo);
	}

	private static String reason() {
		return "{\"reason\":\"OTHER\"}";
	}

	private TestHttpClient loggedIn(String email) throws Exception {
		TestHttpClient client = new TestHttpClient(port);
		client.get("/api/v1/auth/csrf");
		Response login = client.post("/api/v1/auth/login",
				"{\"identifier\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}");
		assertThat(login.status()).isEqualTo(200);
		return client;
	}

}
