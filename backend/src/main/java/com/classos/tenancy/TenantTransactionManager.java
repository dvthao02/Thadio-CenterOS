package com.classos.tenancy;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Optional;
import java.util.UUID;

import javax.sql.DataSource;

import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.JdbcTransactionObjectSupport;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Transaction manager của pool tenant (ADR-017). Nơi DUY NHẤT đặt {@code search_path}: khi bắt đầu một transaction, nó lấy
 * tenant từ {@link TenantContextSource}, tra schema trong registry (bắt buộc ACTIVE), rồi chạy
 * {@code set_config('search_path', ?, true)} trên chính connection của transaction. MyBatis-Spring lấy connection qua cùng
 * DataSource nên dùng đúng connection này. {@code true} nghĩa là chỉ có hiệu lực trong transaction và tự trả về mặc định khi
 * commit hoặc rollback, nên connection quay lại pool sạch.
 *
 * <p>Đóng cửa: không có context, tenant lạ hoặc không ACTIVE thì ném lỗi TRƯỚC khi lấy connection. Nếu đặt search_path
 * thất bại thì rollback và trả connection ngay (không rò pool).
 */
public class TenantTransactionManager extends DataSourceTransactionManager {

	private static final Object CONTEXT_KEY = new Object();

	private final TenantContextSource contextSource;
	private final TenantRegistry registry;

	public TenantTransactionManager(DataSource dataSource, TenantContextSource contextSource, TenantRegistry registry) {
		super(dataSource);
		this.contextSource = contextSource;
		this.registry = registry;
	}

	/** Tenant của transaction tenant đang chạy trên luồng này (trong cùng transaction), rỗng nếu không có. */
	public static Optional<UUID> currentTransactionTenantId() {
		Deque<TenantContext> stack = stack();
		return stack == null || stack.isEmpty() ? Optional.empty() : Optional.of(stack.peek().tenantId());
	}

	@Override
	protected void doBegin(Object transaction, TransactionDefinition definition) {
		UUID tenantId = contextSource.currentTenantId()
				.orElseThrow(() -> new TenantContextException("Không có context tenant: từ chối bắt đầu transaction tenant."));
		TenantContext context = registry.resolveActive(tenantId);
		super.doBegin(transaction, definition);
		try {
			Connection connection = ((JdbcTransactionObjectSupport) transaction).getConnectionHolder().getConnection();
			applySearchPath(connection, context);
		}
		catch (SQLException ex) {
			releaseAfterFailure(transaction);
			throw new CannotCreateTransactionException("Không đặt được search_path cho transaction tenant", ex);
		}
		catch (RuntimeException | Error ex) {
			releaseAfterFailure(transaction);
			throw ex;
		}
		push(context);
	}

	@Override
	protected void doCleanupAfterCompletion(Object transaction) {
		pop();
		super.doCleanupAfterCompletion(transaction);
	}

	private static void applySearchPath(Connection connection, TenantContext context) throws SQLException {
		// Bind parameter, giá trị do server dựng và đã kiểm tra định dạng; không ghép chuỗi từ input.
		try (PreparedStatement statement = connection.prepareStatement("SELECT set_config('search_path', ?, true)")) {
			statement.setString(1, TenantSearchPath.valueFor(context.schemaName()));
			statement.execute();
		}
	}

	private void releaseAfterFailure(Object transaction) {
		try {
			Connection connection = ((JdbcTransactionObjectSupport) transaction).getConnectionHolder().getConnection();
			connection.rollback();
		}
		catch (SQLException | RuntimeException ignored) {
			// Dù rollback lỗi vẫn phải trả connection; pool sẽ loại connection hỏng.
		}
		super.doCleanupAfterCompletion(transaction);
	}

	private static Deque<TenantContext> stack() {
		@SuppressWarnings("unchecked")
		Deque<TenantContext> stack = (Deque<TenantContext>) TransactionSynchronizationManager.getResource(CONTEXT_KEY);
		return stack;
	}

	// Các transaction trên một luồng lồng nhau theo thứ tự vào-sau-ra-trước, nên dùng ngăn xếp (REQUIRES_NEW đẩy thêm một lớp).
	private static void push(TenantContext context) {
		Deque<TenantContext> stack = stack();
		if (stack == null) {
			stack = new ArrayDeque<>();
			TransactionSynchronizationManager.bindResource(CONTEXT_KEY, stack);
		}
		stack.push(context);
	}

	private static void pop() {
		Deque<TenantContext> stack = stack();
		if (stack == null) {
			return;
		}
		if (!stack.isEmpty()) {
			stack.pop();
		}
		if (stack.isEmpty()) {
			TransactionSynchronizationManager.unbindResource(CONTEXT_KEY);
		}
	}

}
