package com.classos.platform.tenant;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.EnumSet;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import com.classos.tenancy.registry.TenantStatus;

class TenantStatusTest {

	@Test
	@DisplayName("Bảng chuyển trạng thái đúng như thiết kế")
	void shouldMatchTransitionMatrix() {
		assertThat(TenantStatus.PROVISIONING.allowedTargets()).containsExactlyInAnyOrder(TenantStatus.ACTIVE, TenantStatus.FAILED);
		assertThat(TenantStatus.ACTIVE.allowedTargets()).containsExactlyInAnyOrder(TenantStatus.SUSPENDED, TenantStatus.ARCHIVED);
		assertThat(TenantStatus.FAILED.allowedTargets()).containsExactlyInAnyOrder(TenantStatus.PROVISIONING, TenantStatus.ARCHIVED);
		assertThat(TenantStatus.SUSPENDED.allowedTargets()).containsExactlyInAnyOrder(TenantStatus.ACTIVE, TenantStatus.ARCHIVED);
	}

	@Test
	@DisplayName("ARCHIVED là điểm cuối: không chuyển đi đâu được")
	void shouldNotLeaveArchived() {
		for (TenantStatus target : TenantStatus.values()) {
			assertThat(TenantStatus.ARCHIVED.canTransitionTo(target)).isFalse();
		}
	}

	@Test
	@DisplayName("Mọi thao tác của quản trị viên đều là bước hợp lệ trong bảng chuyển trạng thái")
	void shouldKeepAdminActionsInsideTransitionMatrix() {
		for (TenantAction action : TenantAction.values()) {
			for (TenantStatus from : action.allowedFrom()) {
				assertThat(from.canTransitionTo(action.target()))
						.as("%s từ %s sang %s", action, from, action.target()).isTrue();
			}
		}
	}

	@Test
	@DisplayName("Quản trị viên không thể đưa tổ chức về PROVISIONING hoặc ACTIVE từ PROVISIONING/FAILED (việc của hệ thống)")
	void shouldNotLetAdminsDriveProvisioningStates() {
		for (TenantAction action : TenantAction.values()) {
			assertThat(action.target()).isNotIn(TenantStatus.PROVISIONING, TenantStatus.FAILED);
			assertThat(action.allowedFrom()).doesNotContain(TenantStatus.PROVISIONING);
			assertThat(action.isAllowedFrom(TenantStatus.ARCHIVED)).isFalse();
		}
		assertThat(TenantAction.REACTIVATE.allowedFrom()).isEqualTo(EnumSet.of(TenantStatus.SUSPENDED));
	}

}
