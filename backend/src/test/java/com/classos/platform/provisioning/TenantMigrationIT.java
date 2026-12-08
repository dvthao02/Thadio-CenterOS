package com.classos.platform.provisioning;

import static com.classos.support.ProvisioningTestSupport.count;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;

import com.classos.support.AbstractTenantIT;
import com.classos.support.TestPostgres;
import com.classos.tenancy.registry.TenantMapper;
import com.classos.tenancy.registry.TenantStatus;

/** Áp migration tenant mới cho mọi tổ chức ACTIVE và SUSPENDED (nợ ADR-016, PA-07): đúng tổ chức, đúng quyền, lỗi một nơi không lan sang nơi khác. */
class TenantMigrationIT extends AbstractTenantIT {

	private static final String WITH_V002 = "classpath:db/migration/tenant,classpath:db/test-migration/upgrade";

	@Autowired
	private TenantMapper tenantMapper;

	@Value("${classos.db.url}")
	private String url;

	@Autowired
	private SchemaStateMapper schemaStates;

	private ProvisionedTenant a;
	private ProvisionedTenant b;

	@BeforeEach
	void setUp() throws SQLException {
		TestPostgres.clearIdentity();
		TestPostgres.clearTenants();
		a = provisionTenant("to-chuc-a", "chu.a@example.com");
		b = provisionTenant("to-chuc-b", "chu.b@example.com");
	}

	@Test
	@DisplayName("Mọi tổ chức ACTIVE nhận migration mới; role tenant dùng được bảng mới nhưng không đụng lịch sử Flyway; chạy lại là vô hại")
	void shouldMigrateAllActiveTenants() throws SQLException {
		TenantMigrationService service = serviceWith(WITH_V002);

		TenantMigrationService.Report report = service.migrateAll();

		assertThat(report.isSuccessful()).isTrue();
		assertThat(report.succeeded()).containsExactlyInAnyOrder(a.id(), b.id());
		for (ProvisionedTenant tenant : new ProvisionedTenant[] { a, b }) {
			assertThat(count(tenant.schema(), "migrate_probe")).isEqualTo(1);
			assertThat(count(tenant.schema(), "flyway_schema_history")).isEqualTo(com.classos.support.ProvisioningTestSupport.tenantMigrationCount() + 1);
			try (Connection connection = TestPostgres.connect(TestPostgres.TENANT_USER, TestPostgres.TENANT_PW);
					Statement statement = connection.createStatement()) {
				assertThat(statement.executeUpdate("UPDATE \"" + tenant.schema() + "\".migrate_probe SET note = 'sửa'")).isEqualTo(1);
				assertThatThrownBy(() -> statement.executeQuery("SELECT * FROM \"" + tenant.schema() + "\".flyway_schema_history"))
						.hasMessageContaining("permission denied");
			}
		}

		assertThat(service.migrateAll().isSuccessful()).isTrue();
		assertThat(count(a.schema(), "flyway_schema_history")).isEqualTo(com.classos.support.ProvisioningTestSupport.tenantMigrationCount() + 1);
	}

	@Test
	@DisplayName("Tổ chức tạm khóa cũng được cập nhật, tổ chức đã lưu trữ bị bỏ qua; một tổ chức lỗi được báo riêng và ghi lại, tổ chức kia vẫn xong")
	void shouldIncludeSuspendedSkipArchivedAndIsolateFailures() throws SQLException {
		TestPostgres.execute("UPDATE platform.tenants SET status = 'SUSPENDED' WHERE id = ?", b.id());
		UUID c = provisionTenant("to-chuc-c", "chu.c@example.com").id();
		String cSchema = (String) TestPostgres.scalar("SELECT schema_name FROM platform.tenants WHERE id = ?", c);
		ProvisionedTenant d = provisionTenant("to-chuc-d", "chu.d@example.com");
		TestPostgres.execute("UPDATE platform.tenants SET status = 'ARCHIVED' WHERE id = ?", d.id());
		// Bảng trùng tên làm V002 hỏng ở đúng tổ chức C.
		TestPostgres.execute("CREATE TABLE \"" + cSchema + "\".migrate_probe (x int)");

		TenantMigrationService.Report report = serviceWith(WITH_V002).migrateAll();

		assertThat(report.isSuccessful()).isFalse();
		assertThat(report.succeeded()).containsExactlyInAnyOrder(a.id(), b.id());
		assertThat(report.failed()).containsExactly(c);
		assertThat(count(a.schema(), "migrate_probe")).isEqualTo(1);
		assertThat(count(b.schema(), "migrate_probe")).isEqualTo(1);
		assertThatThrownBy(() -> count(d.schema(), "migrate_probe")).isInstanceOf(SQLException.class);
		assertThat(schemaStates.find(a.id()).orElseThrow().version).isEqualTo("900");
		assertThat(schemaStates.find(c).orElseThrow().errorCode).isEqualTo(ProvisionErrorCode.MIGRATION_FAILED);
		assertThat(schemaStates.find(c).orElseThrow().version).isEqualTo(com.classos.support.ProvisioningTestSupport.latestTenantVersion());
		assertThat(count(cSchema, "flyway_schema_history")).isEqualTo(com.classos.support.ProvisioningTestSupport.tenantMigrationCount());
		assertThat(tenantMapper.findById(b.id()).orElseThrow().getStatus()).isEqualTo(TenantStatus.SUSPENDED);
	}

	@Test
	@DisplayName("Schema không do hệ thống tạo (không có lịch sử Flyway) bị từ chối, không bị chạm tới")
	void shouldRefuseSchemaWithoutMigrationHistory() throws SQLException {
		TestPostgres.execute("DROP TABLE \"" + a.schema() + "\".flyway_schema_history");

		TenantMigrationService.Report report = serviceWith(WITH_V002).migrateAll();

		assertThat(report.failed()).containsExactly(a.id());
		assertThat(report.succeeded()).containsExactly(b.id());
		assertThatThrownBy(() -> count(a.schema(), "migrate_probe")).isInstanceOf(SQLException.class);
	}

	private TenantMigrationService serviceWith(String migrationLocation) {
		ProvisioningProperties properties = new ProvisioningProperties(true, Duration.ofSeconds(5), false, Duration.ofMinutes(10), 3, migrationLocation);
		return new TenantMigrationService(tenantMapper,
				new TenantSchemaProvisioner(url, TestPostgres.MIGRATION_USER, TestPostgres.MIGRATION_PW, properties),
				schemaStates, java.time.Clock.systemUTC());
	}

}
