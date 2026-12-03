package com.classos.tenancy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.SQLException;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.test.context.TestPropertySource;

import com.classos.management.probe.TenantProbeMapper;
import com.classos.management.probe.TenantProbeService;
import com.classos.management.probe.TenantProbeService.Snapshot;
import com.classos.support.AbstractTenantIT;
import com.classos.support.TestPostgres;
import com.zaxxer.hikari.HikariDataSource;

/**
 * Pool tenant chỉ có MỘT connection: mọi transaction dùng lại đúng connection vật lý đó, nên nếu search_path hay dữ liệu rò
 * từ tenant này sang tenant khác thì test sẽ thấy ngay (SEC-003 ở mức cơ chế).
 */
@TestPropertySource(properties = "classos.db.tenant.maximum-pool-size=1")
class TenantTransactionIT extends AbstractTenantIT {

	@Autowired
	private TenantExecutor executor;

	@Autowired
	private TenantProbeService probe;

	@Autowired
	private TenantProbeMapper mapper;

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
	@DisplayName("Pool tenant có đúng 1 connection, kết nối bằng role classos_tenant")
	void shouldUseSingleConnectionPoolWithTenantRole() {
		assertThat(tenantDataSource.getMaximumPoolSize()).isEqualTo(1);

		Snapshot snapshot = executor.call(a.id(), probe::snapshot);

		assertThat(snapshot.currentUser()).isEqualTo(TestPostgres.TENANT_USER);
	}

	@Test
	@DisplayName("Trong transaction: search_path = pg_catalog + đúng schema của tenant; ngoài transaction trên CÙNG connection: về lại pg_catalog")
	void shouldSetSearchPathOnlyInsideTransactionOnSamePhysicalConnection() {
		Snapshot inside = executor.call(a.id(), probe::snapshot);
		Snapshot outside = probe.snapshotOutsideTransaction();

		assertThat(inside.searchPath()).isEqualTo("pg_catalog, " + a.schema());
		assertThat(outside.searchPath()).isEqualTo("pg_catalog");
		assertThat(outside.backendPid()).as("cùng một connection vật lý").isEqualTo(inside.backendPid());
	}

	@Test
	@DisplayName("A → B → A trên một connection: mỗi lần chỉ thấy dữ liệu của đúng tenant, kể cả dòng cùng UUID")
	void shouldNotLeakDataWhenAlternatingTenantsOnSingleConnection() {
		for (int round = 0; round < 5; round++) {
			assertThat(executor.call(a.id(), () -> probe.branchName(SAME_ID))).contains("Cơ sở của A");
			assertThat(executor.call(b.id(), () -> probe.branchName(SAME_ID))).contains("Cơ sở của B");
			assertThat(executor.call(a.id(), probe::branchNames)).contains("Cơ sở của A").doesNotContain("Cơ sở của B");
			assertThat(executor.call(b.id(), probe::branchNames)).contains("Cơ sở của B").doesNotContain("Cơ sở của A");
		}
	}

	@Test
	@DisplayName("Rollback do exception: dữ liệu ghi dở không còn, search_path về mặc định, tenant kế tiếp không bị ảnh hưởng")
	void shouldRollBackAndResetContextAfterException() {
		UUID id = UUID.randomUUID();
		Snapshot before = executor.call(a.id(), probe::snapshot);

		assertThatThrownBy(() -> executor.call(a.id(), () -> {
			probe.insertThenFail(id, "Ghi dở của A");
			return null;
		})).isInstanceOf(IllegalStateException.class);

		Snapshot outside = probe.snapshotOutsideTransaction();
		assertThat(outside.searchPath()).isEqualTo("pg_catalog");
		assertThat(outside.backendPid()).isEqualTo(before.backendPid());
		assertThat(executor.call(a.id(), () -> probe.branchName(id))).isEmpty();
		assertThat(executor.call(b.id(), () -> probe.branchName(id))).isEmpty();
		assertThat(executor.call(b.id(), probe::snapshot).searchPath()).isEqualTo("pg_catalog, " + b.schema());
	}

	@Test
	@DisplayName("Commit thật: dữ liệu ghi ở A thấy được ở A, không thấy ở B")
	void shouldCommitOnlyIntoOwnTenant() {
		UUID id = UUID.randomUUID();

		executor.call(a.id(), () -> {
			probe.insertBranch(id, "Mới của A");
			return null;
		});

		assertThat(executor.call(a.id(), () -> probe.branchName(id))).contains("Mới của A");
		assertThat(executor.call(b.id(), () -> probe.branchName(id))).isEmpty();
	}

	@Test
	@DisplayName("Transaction chỉ-đọc vẫn đặt được search_path; ghi trong transaction chỉ-đọc bị PostgreSQL từ chối")
	void shouldWorkInReadOnlyTransaction() {
		assertThat(executor.inTransaction(a.id(), true, mapper::branchNames)).contains("Cơ sở của A");
		assertThat(executor.inTransaction(b.id(), true, mapper::searchPath)).isEqualTo("pg_catalog, " + b.schema());

		assertThatThrownBy(() -> executor.inTransaction(a.id(), true, () -> mapper.insertBranch(UUID.randomUUID(), "x")))
				.hasStackTraceContaining("read-only");
	}

	@Test
	@DisplayName("Transaction tham gia lồng nhau (cùng tenant) dùng chung một connection và một search_path")
	void shouldJoinNestedTransactionOfSameTenant() {
		Snapshot[] inner = new Snapshot[1];

		Snapshot outer = executor.call(a.id(), () -> executor.inTransaction(a.id(), false, () -> {
			Snapshot first = probe.snapshot();
			inner[0] = probe.snapshot();
			return first;
		}));

		assertThat(inner[0].backendPid()).isEqualTo(outer.backendPid());
		assertThat(inner[0].searchPath()).isEqualTo("pg_catalog, " + a.schema());
	}

	@Test
	@DisplayName("Pool không rò connection sau mọi tình huống trên (kể cả rollback)")
	void shouldNotLeakPoolConnections() {
		executor.call(a.id(), probe::snapshot);
		assertThatThrownBy(() -> executor.call(b.id(), () -> {
			probe.insertThenFail(UUID.randomUUID(), "x");
			return null;
		})).isInstanceOf(IllegalStateException.class);
		executor.call(b.id(), probe::snapshot);

		assertThat(tenantDataSource.getHikariPoolMXBean().getActiveConnections()).isZero();
	}

}
