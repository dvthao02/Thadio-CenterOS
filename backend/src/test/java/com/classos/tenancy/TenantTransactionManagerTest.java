package com.classos.tenancy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.UUID;

import javax.sql.DataSource;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.DefaultTransactionDefinition;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import com.classos.common.error.ApiException;
import com.classos.common.error.ErrorCode;

/** Hành vi của TenantTransactionManager với DataSource giả: thứ tự thao tác, đóng cửa, không rò connection khi lỗi. */
class TenantTransactionManagerTest {

	private static final String SET_SQL = "SELECT set_config('search_path', ?, true)";

	private final DataSource dataSource = mock(DataSource.class);
	private final Connection connection = mock(Connection.class);
	private final PreparedStatement statement = mock(PreparedStatement.class);
	private final TenantRegistry registry = mock(TenantRegistry.class);
	private final TenantContextSource source = new TenantContextSource();
	private final UUID tenantId = UUID.randomUUID();
	private TenantTransactionManager manager;

	@BeforeEach
	void setUp() throws SQLException {
		when(dataSource.getConnection()).thenReturn(connection);
		when(connection.prepareStatement(anyString())).thenReturn(statement);
		when(registry.resolveActive(tenantId)).thenReturn(new TenantContext(tenantId, "tnabc123"));
		manager = new TenantTransactionManager(dataSource, source, registry);
	}

	@Test
	@DisplayName("Bắt đầu transaction: đặt search_path cục bộ (tham số bind) trên chính connection của transaction rồi commit")
	void shouldSetLocalSearchPathOnTransactionConnection() throws SQLException {
		try (TenantContextSource.Scope ignored = source.open(tenantId)) {
			TransactionStatus status = manager.getTransaction(new DefaultTransactionDefinition());

			verify(connection).prepareStatement(SET_SQL);
			verify(statement).setString(1, "pg_catalog, tnabc123");
			verify(statement).execute();
			assertThat(TenantTransactionManager.currentTransactionTenantId()).contains(tenantId);

			manager.commit(status);
		}
		verify(connection).commit();
		verify(connection).close();
		assertThat(TenantTransactionManager.currentTransactionTenantId()).isEmpty();
		assertThat(TransactionSynchronizationManager.hasResource(dataSource)).isFalse();
	}

	@Test
	@DisplayName("Rollback cũng dọn context và trả connection")
	void shouldCleanUpOnRollback() throws SQLException {
		try (TenantContextSource.Scope ignored = source.open(tenantId)) {
			TransactionStatus status = manager.getTransaction(new DefaultTransactionDefinition());
			manager.rollback(status);
		}
		verify(connection).rollback();
		verify(connection).close();
		assertThat(TenantTransactionManager.currentTransactionTenantId()).isEmpty();
	}

	@Test
	@DisplayName("Không có context: từ chối TRƯỚC khi lấy connection")
	void shouldFailClosedWithoutContextBeforeTakingConnection() {
		assertThatThrownBy(() -> manager.getTransaction(new DefaultTransactionDefinition()))
				.isInstanceOf(TenantContextException.class);

		verifyNoInteractions(dataSource);
		verifyNoInteractions(registry);
	}

	@Test
	@DisplayName("Tenant không ACTIVE hoặc không tồn tại: từ chối trước khi lấy connection")
	void shouldFailClosedForInactiveTenantBeforeTakingConnection() {
		UUID suspended = UUID.randomUUID();
		when(registry.resolveActive(suspended)).thenThrow(new ApiException(ErrorCode.TENANT_UNAVAILABLE, "x"));

		try (TenantContextSource.Scope ignored = source.open(suspended)) {
			assertThatThrownBy(() -> manager.getTransaction(new DefaultTransactionDefinition()))
					.isInstanceOfSatisfying(ApiException.class, e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.TENANT_UNAVAILABLE));
		}
		verifyNoInteractions(dataSource);
	}

	@Test
	@DisplayName("Đặt search_path thất bại: rollback, trả connection, không để lại context hay connection gắn vào luồng")
	void shouldReleaseConnectionWhenSettingSearchPathFails() throws SQLException {
		when(connection.prepareStatement(anyString())).thenThrow(new SQLException("lỗi giả lập"));

		try (TenantContextSource.Scope ignored = source.open(tenantId)) {
			assertThatThrownBy(() -> manager.getTransaction(new DefaultTransactionDefinition()))
					.isInstanceOf(CannotCreateTransactionException.class);
		}

		verify(connection).rollback();
		verify(connection).close();
		verify(connection, never()).commit();
		assertThat(TenantTransactionManager.currentTransactionTenantId()).isEmpty();
		assertThat(TransactionSynchronizationManager.hasResource(dataSource)).isFalse();
	}

	@Test
	@DisplayName("Lỗi khi thực thi set_config (không phải khi chuẩn bị câu lệnh) cũng dọn sạch")
	void shouldReleaseConnectionWhenExecutionFails() throws SQLException {
		when(statement.execute()).thenThrow(new SQLException("lỗi giả lập"));

		try (TenantContextSource.Scope ignored = source.open(tenantId)) {
			assertThatThrownBy(() -> manager.getTransaction(new DefaultTransactionDefinition()))
					.isInstanceOf(CannotCreateTransactionException.class);
		}
		verify(connection).close();
		assertThat(TenantTransactionManager.currentTransactionTenantId()).isEmpty();
	}

}
