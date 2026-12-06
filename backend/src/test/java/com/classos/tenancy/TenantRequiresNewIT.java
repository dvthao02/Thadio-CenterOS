package com.classos.tenancy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.SQLException;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.TestPropertySource;

import com.classos.management.probe.TenantProbeMapper;
import com.classos.management.probe.TenantProbeService;
import com.classos.management.probe.TenantProbeService.Snapshot;
import com.classos.support.AbstractTenantIT;
import com.classos.support.TestPostgres;

/**
 * Bổ sung review TASK-012: giao dịch REQUIRES_NEW lồng nhau dùng connection thứ hai nhưng cùng tenant; rollback bên trong không kéo
 * theo bên ngoài; không bao giờ đổi sang tenant khác giữa chừng; connection trả về pool sạch. Pool ≥ 2 vì REQUIRES_NEW giữ hai connection.
 */
@TestPropertySource(properties = "classos.db.tenant.maximum-pool-size=2")
class TenantRequiresNewIT extends AbstractTenantIT {

	@Autowired
	private TenantExecutor executor;

	@Autowired
	private TenantProbeService probe;

	@Autowired
	private TenantProbeMapper mapper;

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
	@DisplayName("REQUIRES_NEW cùng tenant: connection khác nhưng search_path vẫn đúng schema của tenant; sau khi xong, tenant B dùng lại được connection sạch")
	void shouldKeepSameTenantSchemaInNewTransaction() {
		Snapshot[] pair = new Snapshot[2];
		executor.call(a.id(), () -> executor.inTransaction(a.id(), false, () -> {
			pair[0] = probe.snapshot();
			pair[1] = probe.snapshotInNewTransaction();
			return null;
		}));

		assertThat(pair[1].backendPid()).isNotEqualTo(pair[0].backendPid());
		assertThat(pair[0].searchPath()).isEqualTo("pg_catalog, " + a.schema());
		assertThat(pair[1].searchPath()).isEqualTo("pg_catalog, " + a.schema());
		assertThat(executor.call(b.id(), probe::snapshot).searchPath()).isEqualTo("pg_catalog, " + b.schema());
	}

	@Test
	@DisplayName("Lỗi ở giao dịch REQUIRES_NEW bên trong chỉ rollback phần bên trong; phần bên ngoài (bắt lỗi) vẫn commit dữ liệu của nó")
	void shouldRollBackOnlyInnerTransaction() {
		UUID outerRow = UUID.randomUUID();
		UUID innerRow = UUID.randomUUID();

		executor.call(a.id(), () -> executor.inTransaction(a.id(), false, () -> {
			probe.insertBranch(outerRow, "Ngoài");
			assertThatThrownBy(() -> probe.insertInNewTransactionThenFail(innerRow, "Trong")).isInstanceOf(IllegalStateException.class);
			return null;
		}));

		assertThat(executor.call(a.id(), () -> probe.branchName(outerRow))).contains("Ngoài");
		assertThat(executor.call(a.id(), () -> probe.branchName(innerRow))).isEmpty();
	}

	@Test
	@DisplayName("Trong giao dịch của tenant A, REQUIRES_NEW không thể chuyển sang tenant B: đóng cửa, dữ liệu B không bị chạm")
	void shouldRefuseSwitchingTenantInNewTransaction() {
		assertThatThrownBy(() -> executor.call(a.id(), () -> executor.inTransaction(a.id(), false, () ->
				executor.call(b.id(), probe::snapshotInNewTransaction)))).isInstanceOf(TenantContextException.class);
		assertThat(executor.call(b.id(), () -> probe.branchNames())).containsExactly("Chi nhánh chính");
	}

}
