package com.classos.tenancy;

import java.util.UUID;
import java.util.function.Supplier;

import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.classos.tenancy.TenantContextSource.Scope;

/**
 * Chạy việc trong phạm vi một tenant cho job nền và test (request web đã có context từ bộ kiểm quyền). Job phải TỰ xác định
 * tenant ở đây; luồng không thừa kế context của luồng khác. Tra registry ngay từ đầu nên tenant lạ hoặc không ACTIVE bị từ chối
 * trước khi chạy bất cứ việc gì. Scope luôn được dọn kể cả khi có exception.
 */
public class TenantExecutor {

	private final TenantContextSource contextSource;
	private final TenantRegistry registry;
	private final PlatformTransactionManager tenantTransactionManager;

	public TenantExecutor(TenantContextSource contextSource, TenantRegistry registry,
			PlatformTransactionManager tenantTransactionManager) {
		this.contextSource = contextSource;
		this.registry = registry;
		this.tenantTransactionManager = tenantTransactionManager;
	}

	/** Chạy {@code work} với context tenant; {@code work} tự mở transaction tenant (thường qua service {@code @Transactional}). */
	public <T> T call(UUID tenantId, Supplier<T> work) {
		registry.resolveActive(tenantId);
		rejectDifferentTenantTransaction(tenantId);
		try (Scope ignored = contextSource.open(tenantId)) {
			return work.get();
		}
	}

	public void run(UUID tenantId, Runnable work) {
		call(tenantId, () -> {
			work.run();
			return null;
		});
	}

	/** Tiện ích: chạy {@code work} trong MỘT transaction tenant (commit nếu xong, rollback nếu exception). */
	public <T> T inTransaction(UUID tenantId, boolean readOnly, Supplier<T> work) {
		return call(tenantId, () -> {
			TransactionTemplate template = new TransactionTemplate(tenantTransactionManager);
			template.setReadOnly(readOnly);
			return template.execute(status -> work.get());
		});
	}

	// Không đổi tenant giữa transaction đang chạy (AGENTS.md §6.3): transaction lồng tham gia transaction hiện có nên không đặt lại search_path.
	private static void rejectDifferentTenantTransaction(UUID tenantId) {
		TenantTransactionManager.currentTransactionTenantId().ifPresent(active -> {
			if (!active.equals(tenantId)) {
				throw new TenantContextException("Không được chuyển tenant khi đang trong một transaction tenant khác.");
			}
		});
	}

}
