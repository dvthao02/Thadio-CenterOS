package com.classos.platform.provisioning;

import static com.classos.support.ProvisioningTestSupport.count;
import static com.classos.support.ProvisioningTestSupport.latestJobError;
import static com.classos.support.ProvisioningTestSupport.latestJobStatus;
import static com.classos.support.ProvisioningTestSupport.schemaExists;
import static com.classos.support.ProvisioningTestSupport.schemaOf;
import static com.classos.support.ProvisioningTestSupport.tenantStatus;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.SQLException;
import java.time.Duration;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;

import com.classos.common.error.ApiException;
import com.classos.common.error.ErrorCode;
import com.classos.identity.account.UserService;
import com.classos.platform.tenant.CreateTenantRequest;
import com.classos.platform.tenant.TenantDetailResponse;
import com.classos.platform.tenant.TenantRegistrationService;
import com.classos.platform.tenant.TenantService;
import com.classos.support.AbstractIntegrationTest;
import com.classos.support.TestPostgres;

/** DB-002: đường lỗi của việc tạo schema (migration hỏng, kiểm tra thất bại, schema lạ), ghi trạng thái, thử lại an toàn. */
class TenantProvisioningFailureIT extends AbstractIntegrationTest {

	@Autowired
	private TenantProvisioningService healthyService;

	@Autowired
	private TenantProvisioningStore store;

	@Autowired
	private TenantRegistrationService registration;

	@Autowired
	private TenantService tenantService;

	@Autowired
	private UserService userService;

	@Value("${classos.db.url}")
	private String url;

	@BeforeEach
	void setUp() throws SQLException {
		TestPostgres.clearIdentity();
		TestPostgres.clearTenants();
		userService.createUser("chu@example.com", null, "Chủ", "mat-khau-123");
	}

	@Test
	@DisplayName("DB-002: migration hỏng thì tenant và job FAILED với mã cố định, có audit; tenant khác không bị đổi; thông điệp SQL không bị lưu")
	void shouldRecordFailureAndLeaveOtherTenantsUntouched() throws SQLException {
		UUID healthy = createTenant("lop-tot");
		healthyService.processNext();
		String healthySchema = schemaOf(healthy);
		TestPostgres.execute("INSERT INTO \"" + healthySchema + "\".branches (name) VALUES ('Dữ liệu của tổ chức tốt')");
		UUID broken = createTenant("lop-hong");

		assertThat(serviceWith("classpath:db/test-migration/broken").processNext()).isTrue();

		assertThat(tenantStatus(broken)).isEqualTo("FAILED");
		assertThat(latestJobStatus(broken)).isEqualTo("FAILED");
		assertThat(latestJobError(broken)).isEqualTo("MIGRATION_FAILED");
		assertThat(TestPostgres.scalar("SELECT new_value FROM platform.audit_events WHERE action = 'tenant.provisioning_failed' AND target_id = ?", broken))
				.isEqualTo("FAILED (MIGRATION_FAILED)");
		assertThat(count("platform", "audit_events WHERE new_value ILIKE '%syntax%' OR new_value ILIKE '%THIS IS NOT%'")).isZero();
		// Tenant khác nguyên vẹn.
		assertThat(tenantStatus(healthy)).isEqualTo("ACTIVE");
		assertThat(count(healthySchema, "branches")).isEqualTo(2);
		assertThat(count(healthySchema, "flyway_schema_history")).isEqualTo(com.classos.support.ProvisioningTestSupport.tenantMigrationCount());
	}

	@Test
	@DisplayName("Worker cũ (job đã bị nhận lại do quá hạn khóa) không ghi đè được kết quả của worker mới: không đổi job, tenant hay audit")
	void shouldIgnoreResultFromStaleWorker() throws SQLException {
		UUID id = createTenant("lop-worker-cu");
		TenantProvisioningStore.Claimed first = store.claim().orElseThrow();
		TestPostgres.execute("UPDATE platform.provision_jobs SET locked_until = now() - interval '1 minute' WHERE tenant_id = ?", id);
		TenantProvisioningStore.Claimed second = store.claim().orElseThrow();
		assertThat(second.job().getId()).isEqualTo(first.job().getId());
		assertThat(second.job().getAttempts()).isEqualTo(first.job().getAttempts() + 1);

		// Worker cũ báo thất bại muộn, rồi báo thành công muộn: cả hai đều bị bỏ qua.
		store.markFailed(first.job(), ProvisionErrorCode.MIGRATION_FAILED);
		assertThat(store.markSucceeded(first.job(), "001")).isFalse();

		assertThat(latestJobStatus(id)).isEqualTo("RUNNING");
		assertThat(tenantStatus(id)).isEqualTo("PROVISIONING");
		assertThat(count("platform", "audit_events WHERE action IN ('tenant.provisioning_failed', 'tenant.provisioned')")).isZero();

		// Worker mới (đang giữ lần nhận hiện tại) vẫn ghi được bình thường.
		assertThat(store.markSucceeded(second.job(), "001")).isTrue();
		assertThat(latestJobStatus(id)).isEqualTo("SUCCEEDED");
		assertThat(tenantStatus(id)).isEqualTo("ACTIVE");
	}

	@Test
	@DisplayName("Thử lại: không xóa schema đã tạo dở, tenant về PROVISIONING với job mới, worker chạy tiếp rồi ACTIVE; thử lại khi không FAILED là 409")
	void shouldRetrySafelyWithoutDroppingSchema() throws SQLException {
		UUID id = createTenant("lop-thu-lai");
		serviceWith("classpath:db/test-migration/broken").processNext();
		assertThat(tenantStatus(id)).isEqualTo("FAILED");
		String schema = schemaOf(id);
		Object schemaOidBefore = TestPostgres.scalar("SELECT oid::text FROM pg_namespace WHERE nspname = ?", schema);
		assertThat(schemaOidBefore).isNotNull();

		TenantDetailResponse retried = tenantService.retryProvisioning(id);

		assertThat(retried.status().name()).isEqualTo("PROVISIONING");
		assertThat(retried.provisioning().status()).isEqualTo(ProvisionJobStatus.PENDING);
		assertThat(count("platform", "provision_jobs WHERE tenant_id = '" + id + "'")).isEqualTo(2);
		assertThat(count("platform", "audit_events WHERE action = 'tenant.provision_retried'")).isEqualTo(1);
		assertThatThrownBy(() -> tenantService.retryProvisioning(id))
				.isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.RESOURCE_CONFLICT));

		assertThat(healthyService.processNext()).isTrue();

		assertThat(tenantStatus(id)).isEqualTo("ACTIVE");
		assertThat(latestJobStatus(id)).isEqualTo("SUCCEEDED");
		assertThat(TestPostgres.scalar("SELECT oid::text FROM pg_namespace WHERE nspname = ?", schema)).isEqualTo(schemaOidBefore);
		assertThat(count(schema, "branches")).isEqualTo(1);
		assertThatThrownBy(() -> tenantService.retryProvisioning(id))
				.isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.RESOURCE_CONFLICT));
	}

	@Test
	@DisplayName("Migration chạy xong nhưng thiếu chi nhánh mặc định: VERIFICATION_FAILED, không bao giờ ACTIVE")
	void shouldNeverActivateWhenVerificationFails() throws SQLException {
		UUID id = createTenant("lop-thieu");

		serviceWith("classpath:db/test-migration/no-default-branch").processNext();

		assertThat(tenantStatus(id)).isEqualTo("FAILED");
		assertThat(latestJobError(id)).isEqualTo("VERIFICATION_FAILED");
	}

	@Test
	@DisplayName("Schema đã tồn tại và chứa đối tượng lạ (không có lịch sử Flyway): SCHEMA_CONFLICT, không đụng vào dữ liệu đó")
	void shouldRefuseForeignSchema() throws SQLException {
		UUID id = createTenant("lop-la");
		String schema = schemaOf(id);
		TestPostgres.execute("CREATE SCHEMA \"" + schema + "\"");
		TestPostgres.execute("CREATE TABLE \"" + schema + "\".du_lieu_la (x int)");
		TestPostgres.execute("INSERT INTO \"" + schema + "\".du_lieu_la VALUES (42)");

		healthyService.processNext();

		assertThat(tenantStatus(id)).isEqualTo("FAILED");
		assertThat(latestJobError(id)).isEqualTo("SCHEMA_CONFLICT");
		assertThat(count(schema, "du_lieu_la")).isEqualTo(1);
		assertThat(TestPostgres.scalar("SELECT to_regclass('\"" + schema + "\".flyway_schema_history')")).isNull();
		assertThat(TestPostgres.scalar("SELECT to_regclass('\"" + schema + "\".branches')")).isNull();
	}

	@Test
	@DisplayName("Schema đã tồn tại nhưng còn trống (lần trước chết ngay sau CREATE SCHEMA): được dùng tiếp")
	void shouldAdoptOwnEmptySchema() throws SQLException {
		UUID id = createTenant("lop-trong");
		TestPostgres.execute("CREATE SCHEMA \"" + schemaOf(id) + "\"");

		healthyService.processNext();

		assertThat(tenantStatus(id)).isEqualTo("ACTIVE");
		assertThat(count(schemaOf(id), "branches")).isEqualTo(1);
	}

	@Test
	@DisplayName("Tên schema sai định dạng (kể cả cố tình chèn SQL) bị chặn trước khi chạm DB")
	void shouldRejectMalformedSchemaNameBeforeTouchingDatabase() throws SQLException {
		for (String bad : new String[] { "tn\"; DROP SCHEMA platform CASCADE; --", "platform", "TNABCDEF", "tnabc", "tnabcdefg", "tn abcde", "", "tn-abcde" }) {
			assertThatThrownBy(() -> provisionerWith("classpath:db/migration/tenant").provision(UUID.randomUUID(), bad))
					.isInstanceOfSatisfying(ProvisioningException.class,
							e -> assertThat(e.getErrorCode()).isEqualTo(ProvisionErrorCode.UNEXPECTED));
		}
		assertThat(schemaExists("platform")).isTrue();
		assertThat(count("platform", "tenants")).isZero();
	}

	// ---------- Tiện ích ----------

	private UUID createTenant(String slug) {
		return registration.create(new CreateTenantRequest(slug, "Tổ chức " + slug, "chu@example.com")).id();
	}

	/** Dịch vụ dùng bộ migration tenant khác (test cố ý hỏng) nhưng cùng kho job và trạng thái thật. */
	private TenantProvisioningService serviceWith(String migrationLocation) {
		return new TenantProvisioningService(store, provisionerWith(migrationLocation), properties(migrationLocation));
	}

	private TenantSchemaProvisioner provisionerWith(String migrationLocation) {
		return new TenantSchemaProvisioner(url, TestPostgres.MIGRATION_USER, TestPostgres.MIGRATION_PW, properties(migrationLocation));
	}

	private static ProvisioningProperties properties(String migrationLocation) {
		return new ProvisioningProperties(true, Duration.ofSeconds(5), false, Duration.ofMinutes(10), 3, migrationLocation);
	}

}
