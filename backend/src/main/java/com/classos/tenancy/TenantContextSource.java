package com.classos.tenancy;

import java.util.Optional;
import java.util.UUID;

import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;

import com.classos.security.AccessContext;

/**
 * Cho biết transaction tenant sắp bắt đầu thuộc tenant nào. Chỉ có hai nguồn, cả hai đều do server xác lập:
 * <ol>
 * <li>request web: {@link AccessContext} do bộ kiểm quyền đặt vào request SAU khi kiểm membership, quyền và trạng thái tenant;</li>
 * <li>job nền và test: một scope tường minh qua {@link #open(UUID)} (try-with-resources).</li>
 * </ol>
 * Hai nguồn cùng có mà khác tenant thì ném lỗi. Luồng khác (async, executor) không thừa kế nguồn nào, nên đóng cửa.
 * {@code ThreadLocal} ở đây chỉ chuyển "tenant nào" tới lúc bắt đầu transaction; việc cách ly dữ liệu do
 * {@code set_config(..., true)} trong chính transaction bảo đảm.
 */
public class TenantContextSource {

	private static final ThreadLocal<UUID> SCOPE = new ThreadLocal<>();

	/** Scope tường minh; đóng lại sẽ khôi phục giá trị trước đó (cho phép lồng cùng một tenant). */
	public static final class Scope implements AutoCloseable {

		private final UUID previous;
		private boolean closed;

		private Scope(UUID previous) {
			this.previous = previous;
		}

		@Override
		public void close() {
			if (closed) {
				return;
			}
			closed = true;
			if (previous == null) {
				SCOPE.remove();
			}
			else {
				SCOPE.set(previous);
			}
		}

	}

	public Scope open(UUID tenantId) {
		if (tenantId == null) {
			throw new TenantContextException("Thiếu tenantId.");
		}
		UUID existing = SCOPE.get();
		if (existing != null && !existing.equals(tenantId)) {
			throw new TenantContextException("Không được chuyển sang tenant khác khi đang trong phạm vi của một tenant.");
		}
		UUID fromRequest = fromRequest();
		if (fromRequest != null && !fromRequest.equals(tenantId)) {
			throw new TenantContextException("Phạm vi tenant xung đột với tenant của request hiện tại.");
		}
		SCOPE.set(tenantId);
		return new Scope(existing);
	}

	/** Tenant của transaction sắp bắt đầu; rỗng nếu không có nguồn nào (người gọi phải đóng cửa). */
	public Optional<UUID> currentTenantId() {
		UUID scoped = SCOPE.get();
		UUID fromRequest = fromRequest();
		if (scoped != null && fromRequest != null && !scoped.equals(fromRequest)) {
			throw new TenantContextException("Context tenant xung đột giữa request và phạm vi tường minh.");
		}
		return Optional.ofNullable(scoped != null ? scoped : fromRequest);
	}

	private static UUID fromRequest() {
		RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
		if (attributes == null) {
			return null;
		}
		Object value = attributes.getAttribute(AccessContext.REQUEST_ATTRIBUTE, RequestAttributes.SCOPE_REQUEST);
		return value instanceof AccessContext context ? context.tenantId() : null;
	}

}
