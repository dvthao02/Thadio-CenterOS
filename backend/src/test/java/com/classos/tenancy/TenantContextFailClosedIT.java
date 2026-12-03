package com.classos.tenancy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.SQLException;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;

import com.classos.common.error.ApiException;
import com.classos.common.error.ErrorCode;
import com.classos.management.probe.TenantProbeService;
import com.classos.support.AbstractTenantIT;
import com.classos.support.RbacFixtures;
import com.classos.support.TestPostgres;
import com.zaxxer.hikari.HikariDataSource;

/** Đóng cửa (fail closed): thiếu context, tenant không dùng được, luồng khác, ngoài transaction, đổi tenant giữa chừng. */
class TenantContextFailClosedIT extends AbstractTenantIT {

	@Autowired
	private TenantExecutor executor;

	@Autowired
	private TenantContextSource contextSource;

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
	}

	@Test
	@DisplayName("Không có context: transaction tenant bị từ chối và pool không bị giữ connection")
	void shouldRefuseTenantTransactionWithoutContext() {
		assertThatThrownBy(() -> probe.branchNames()).isInstanceOf(TenantContextException.class);
		assertThatThrownBy(() -> probe.snapshot()).isInstanceOf(TenantContextException.class);

		assertThat(tenantDataSource.getHikariPoolMXBean().getActiveConnections()).isZero();
	}

	@Test
	@DisplayName("Truy vấn tenant ngoài mọi transaction: không tìm thấy bảng nào (không rơi vào schema nào), không trả dữ liệu")
	void shouldNotResolveTablesOutsideTenantTransaction() {
		try (TenantContextSource.Scope ignored = contextSource.open(a.id())) {
			// Có scope nhưng KHÔNG có transaction: connection tự động commit mang search_path mặc định = pg_catalog.
			assertThatThrownBy(() -> probe.branchNamesOutsideTransaction())
					.hasStackTraceContaining("branches")
					.hasStackTraceContaining("does not exist");
		}
	}

	@Test
	@DisplayName("Tenant không tồn tại hoặc không ACTIVE (PROVISIONING, FAILED, SUSPENDED, ARCHIVED): executor từ chối trước khi chạy việc")
	void shouldRefuseUnknownOrInactiveTenantInExecutor() throws SQLException {
		assertThatThrownBy(() -> executor.call(UUID.randomUUID(), () -> probe.branchNames()))
				.isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.TENANT_NOT_FOUND));

		for (String status : List.of("PROVISIONING", "FAILED", "SUSPENDED", "ARCHIVED")) {
			UUID id = RbacFixtures.createTenant("lop-" + status.toLowerCase(), status);
			assertThatThrownBy(() -> executor.call(id, () -> probe.branchNames())).as(status)
					.isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.TENANT_UNAVAILABLE));
		}
		assertThat(tenantDataSource.getHikariPoolMXBean().getActiveConnections()).isZero();
	}

	@Test
	@DisplayName("Tạm khóa có hiệu lực ngay ở transaction kế tiếp, kể cả khi scope đã mở từ trước; mở lại thì dùng lại được")
	void shouldNoticeSuspensionAtNextTransaction() throws SQLException {
		try (TenantContextSource.Scope ignored = contextSource.open(a.id())) {
			assertThat(probe.branchNames()).isNotEmpty();

			TestPostgres.execute("UPDATE platform.tenants SET status = 'SUSPENDED' WHERE id = ?", a.id());
			assertThatThrownBy(() -> probe.branchNames())
					.isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.TENANT_UNAVAILABLE));

			TestPostgres.execute("UPDATE platform.tenants SET status = 'ACTIVE' WHERE id = ?", a.id());
			assertThat(probe.branchNames()).isNotEmpty();
		}
	}

	@Test
	@DisplayName("Luồng khác không thừa kế context của luồng đang chạy: đóng cửa")
	void shouldNotPropagateContextToOtherThreads() throws Exception {
		ExecutorService other = Executors.newSingleThreadExecutor();
		try {
			executor.call(a.id(), () -> {
				assertThat(probe.branchNames()).isNotEmpty();
				assertThatThrownBy(() -> other.submit(() -> probe.branchNames()).get())
						.hasRootCauseInstanceOf(TenantContextException.class);
				return null;
			});
		}
		finally {
			other.shutdownNow();
		}
	}

	@Test
	@DisplayName("Đổi sang tenant khác khi đang trong phạm vi hoặc transaction của một tenant: từ chối; cùng tenant thì được")
	void shouldRefuseSwitchingTenantMidway() {
		assertThatThrownBy(() -> executor.call(a.id(), () -> executor.call(b.id(), () -> probe.branchNames())))
				.isInstanceOf(TenantContextException.class);
		assertThatThrownBy(() -> executor.inTransaction(a.id(), false, () -> executor.call(b.id(), () -> probe.branchNames())))
				.isInstanceOf(TenantContextException.class);

		assertThat(executor.call(a.id(), () -> executor.call(a.id(), () -> probe.snapshot().searchPath())))
				.isEqualTo("pg_catalog, " + a.schema());
	}

	@Test
	@DisplayName("Sau khi executor xong, kể cả khi lỗi, scope được dọn: dùng tiếp mà không có context lại bị từ chối")
	void shouldClearScopeAfterExecutorEvenOnFailure() {
		executor.call(a.id(), () -> probe.branchNames());
		assertThatThrownBy(() -> probe.branchNames()).isInstanceOf(TenantContextException.class);

		assertThatThrownBy(() -> executor.call(a.id(), () -> {
			throw new IllegalStateException("lỗi");
		})).isInstanceOf(IllegalStateException.class);
		assertThatThrownBy(() -> probe.branchNames()).isInstanceOf(TenantContextException.class);
		assertThat(contextSource.currentTenantId()).isEmpty();
	}

}
