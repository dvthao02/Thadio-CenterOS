package com.classos.tenancy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import com.classos.identity.access.AccessContext;

class TenantContextSourceTest {

	private final TenantContextSource source = new TenantContextSource();
	private final UUID tenantA = UUID.randomUUID();
	private final UUID tenantB = UUID.randomUUID();

	@AfterEach
	void clean() {
		RequestContextHolder.resetRequestAttributes();
	}

	@Test
	@DisplayName("Không có nguồn nào thì rỗng (người gọi phải đóng cửa)")
	void shouldBeEmptyWithoutAnySource() {
		assertThat(source.currentTenantId()).isEmpty();
	}

	@Test
	@DisplayName("Scope tường minh: có hiệu lực trong khối và được dọn khi đóng, kể cả khi có exception")
	void shouldOpenAndCloseScope() {
		try (TenantContextSource.Scope ignored = source.open(tenantA)) {
			assertThat(source.currentTenantId()).contains(tenantA);
		}
		assertThat(source.currentTenantId()).isEmpty();

		assertThatThrownBy(() -> {
			try (TenantContextSource.Scope ignored = source.open(tenantA)) {
				throw new IllegalStateException("lỗi");
			}
		}).isInstanceOf(IllegalStateException.class);
		assertThat(source.currentTenantId()).isEmpty();
	}

	@Test
	@DisplayName("Scope lồng cùng tenant được phép và khôi phục đúng; lồng tenant khác bị từ chối")
	void shouldAllowSameTenantNestingButRejectDifferent() {
		try (TenantContextSource.Scope outer = source.open(tenantA)) {
			try (TenantContextSource.Scope inner = source.open(tenantA)) {
				assertThat(source.currentTenantId()).contains(tenantA);
			}
			assertThat(source.currentTenantId()).contains(tenantA);
			assertThatThrownBy(() -> source.open(tenantB)).isInstanceOf(TenantContextException.class);
			assertThat(source.currentTenantId()).contains(tenantA);
		}
		assertThat(source.currentTenantId()).isEmpty();
	}

	@Test
	@DisplayName("Request web: lấy tenant từ AccessContext do bộ kiểm quyền đặt; không có AccessContext thì rỗng")
	void shouldReadTenantFromAccessContextOnly() {
		MockHttpServletRequest request = new MockHttpServletRequest();
		request.setAttribute("tenantId", tenantB.toString());
		request.setParameter("tenantId", tenantB.toString());
		request.addHeader("X-Tenant-Id", tenantB.toString());
		RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));

		// Header, tham số, thuộc tính tự đặt: không phải nguồn tin cậy.
		assertThat(source.currentTenantId()).isEmpty();

		request.setAttribute(AccessContext.REQUEST_ATTRIBUTE, accessContext(tenantA));
		assertThat(source.currentTenantId()).contains(tenantA);
	}

	@Test
	@DisplayName("Request và scope khác tenant: từ chối (không đoán)")
	void shouldRejectConflictBetweenRequestAndScope() {
		MockHttpServletRequest request = new MockHttpServletRequest();
		request.setAttribute(AccessContext.REQUEST_ATTRIBUTE, accessContext(tenantA));
		RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));

		assertThatThrownBy(() -> source.open(tenantB)).isInstanceOf(TenantContextException.class);
		try (TenantContextSource.Scope ignored = source.open(tenantA)) {
			assertThat(source.currentTenantId()).contains(tenantA);
		}
	}

	@Test
	@DisplayName("Luồng khác không thừa kế scope: đóng cửa")
	void shouldNotInheritScopeInOtherThreads() throws Exception {
		ExecutorService executor = Executors.newSingleThreadExecutor();
		try (TenantContextSource.Scope ignored = source.open(tenantA)) {
			Callable<Boolean> task = () -> source.currentTenantId().isEmpty();
			assertThat(executor.submit(task).get()).isTrue();
		}
		finally {
			executor.shutdownNow();
		}
	}

	@Test
	@DisplayName("Không nhận tenantId null")
	void shouldRejectNullTenant() {
		assertThatThrownBy(() -> source.open(null)).isInstanceOf(TenantContextException.class);
	}

	private static AccessContext accessContext(UUID tenantId) {
		return new AccessContext(tenantId, UUID.randomUUID(), UUID.randomUUID(), Set.of("OWNER"), Set.of(), Set.of());
	}

}
