package com.classos.platform.provisioning;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.classos.support.RbacFixtures;
import com.classos.support.TestPostgres;

/** Ràng buộc và quyền của bảng platform.provision_jobs (V005) trên PostgreSQL thật. */
class ProvisionJobMigrationIT {

	private UUID tenant;

	@BeforeEach
	void setUp() throws SQLException {
		TestPostgres.clearIdentity();
		TestPostgres.clearTenants();
		tenant = RbacFixtures.createTenant("lop-rang-buoc", "PROVISIONING");
	}

	@Test
	@DisplayName("Mỗi tổ chức chỉ có tối đa một job đang mở (PENDING hoặc RUNNING); job đã kết thúc không chặn job mới")
	void shouldAllowOnlyOneOpenJobPerTenant() throws SQLException {
		insert("PENDING");

		assertThatThrownBy(() -> insert("PENDING")).hasMessageContaining("uq_provision_jobs_open_per_tenant");
		assertThatThrownBy(() -> insert("RUNNING")).hasMessageContaining("uq_provision_jobs_open_per_tenant");

		TestPostgres.execute("UPDATE platform.provision_jobs SET status = 'FAILED', error_code = 'UNEXPECTED', finished_at = now()");
		insert("PENDING");
		assertThat(((Number) TestPostgres.scalar("SELECT count(*) FROM platform.provision_jobs")).intValue()).isEqualTo(2);
	}

	@Test
	@DisplayName("Ràng buộc: FAILED bắt buộc có mã lỗi, mã lỗi phải thuộc danh sách cố định, kết thúc phải có thời điểm")
	void shouldEnforceStatusErrorAndFinishRules() {
		assertThatThrownBy(() -> TestPostgres.execute("INSERT INTO platform.provision_jobs (tenant_id, status, finished_at) VALUES (?, 'FAILED', now())", tenant))
				.hasMessageContaining("ck_provision_jobs_failed_has_error");
		assertThatThrownBy(() -> TestPostgres.execute("INSERT INTO platform.provision_jobs (tenant_id, status, error_code, finished_at) VALUES (?, 'FAILED', 'Lỗi: syntax error near DROP', now())", tenant))
				.hasMessageContaining("ck_provision_jobs_error_code");
		assertThatThrownBy(() -> TestPostgres.execute("INSERT INTO platform.provision_jobs (tenant_id, status, error_code) VALUES (?, 'FAILED', 'UNEXPECTED')", tenant))
				.hasMessageContaining("ck_provision_jobs_finished");
		assertThatThrownBy(() -> TestPostgres.execute("INSERT INTO platform.provision_jobs (tenant_id, status, error_code) VALUES (?, 'PENDING', 'UNEXPECTED')", tenant))
				.hasMessageContaining("ck_provision_jobs_failed_has_error");
		assertThatThrownBy(() -> TestPostgres.execute("INSERT INTO platform.provision_jobs (tenant_id, status) VALUES (?, 'DONE')", tenant))
				.hasMessageContaining("ck_provision_jobs_status");
	}

	@Test
	@DisplayName("Mọi ProvisionJobStatus và ProvisionErrorCode trong code đều qua được ràng buộc của DB")
	void shouldAcceptEveryEnumValue() throws SQLException {
		for (ProvisionErrorCode code : ProvisionErrorCode.values()) {
			UUID id = RbacFixtures.createTenant("lop-" + code.name().toLowerCase().replace('_', '-'), "FAILED");
			TestPostgres.execute("INSERT INTO platform.provision_jobs (tenant_id, status, error_code, finished_at) VALUES (?, 'FAILED', ?, now())", id, code.name());
		}
		for (ProvisionJobStatus status : new ProvisionJobStatus[] { ProvisionJobStatus.PENDING, ProvisionJobStatus.RUNNING }) {
			UUID id = RbacFixtures.createTenant("lop-" + status.name().toLowerCase(), "PROVISIONING");
			TestPostgres.execute("INSERT INTO platform.provision_jobs (tenant_id, status) VALUES (?, ?)", id, status.name());
		}
		assertThat(ProvisionJobStatus.values()).hasSize(4);
	}

	@Test
	@DisplayName("Role runtime không xóa được job, không đổi được tenant_id; chỉ sửa các cột trạng thái")
	void shouldLimitRuntimeRolePrivileges() throws SQLException {
		insert("PENDING");

		try (Connection connection = TestPostgres.connect(TestPostgres.PLATFORM_USER, TestPostgres.PLATFORM_PW);
				Statement statement = connection.createStatement()) {
			assertThatThrownBy(() -> statement.executeUpdate("DELETE FROM platform.provision_jobs")).hasMessageContaining("permission denied");
			assertThatThrownBy(() -> statement.executeUpdate("UPDATE platform.provision_jobs SET tenant_id = gen_random_uuid()")).hasMessageContaining("permission denied");
			assertThatThrownBy(() -> statement.executeUpdate("UPDATE platform.provision_jobs SET created_at = now()")).hasMessageContaining("permission denied");
			assertThat(statement.executeUpdate("UPDATE platform.provision_jobs SET attempts = attempts + 1, updated_at = now()")).isEqualTo(1);
		}
	}

	private void insert(String status) throws SQLException {
		TestPostgres.execute("INSERT INTO platform.provision_jobs (tenant_id, status) VALUES (?, ?)", tenant, status);
	}

}
