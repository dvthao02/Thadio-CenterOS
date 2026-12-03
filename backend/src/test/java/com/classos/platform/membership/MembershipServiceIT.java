package com.classos.platform.membership;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.SQLException;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.classos.common.error.ApiException;
import com.classos.common.error.ErrorCode;
import com.classos.platform.identity.UserService;
import com.classos.support.AbstractIntegrationTest;
import com.classos.support.RbacFixtures;
import com.classos.support.TestPostgres;

class MembershipServiceIT extends AbstractIntegrationTest {

	@Autowired
	private MembershipService membershipService;

	@Autowired
	private UserService userService;

	private UUID tenantId;
	private UUID ownerA;
	private UUID ownerB;
	private UUID teacher;

	@BeforeEach
	void setUp() throws SQLException {
		TestPostgres.clearIdentity();
		TestPostgres.clearTenants();
		tenantId = RbacFixtures.createTenant("to-chuc-a", "ACTIVE");
		ownerA = userService.createUser("owner.a@example.com", null, "Chủ A", "mat-khau-123").getId();
		ownerB = userService.createUser("owner.b@example.com", null, "Chủ B", "mat-khau-123").getId();
		teacher = userService.createUser("teacher@example.com", null, "Giáo viên", "mat-khau-123").getId();
	}

	@Test
	@DisplayName("Cấp membership lưu đúng role và trạng thái ACTIVE")
	void shouldGrantMembershipWithRoles() {
		Membership membership = membershipService.grant(tenantId, teacher, Set.of(TenantRole.TEACHER, TenantRole.MANAGER));

		assertThat(membership.getStatus()).isEqualTo(MembershipStatus.ACTIVE);
		assertThat(roles(membership)).containsExactly("MANAGER", "TEACHER");
	}

	@Test
	@DisplayName("Cấp trùng thì 409; tổ chức hoặc người dùng không tồn tại; thiếu role thì bị từ chối")
	void shouldRejectInvalidGrants() {
		membershipService.grant(tenantId, teacher, Set.of(TenantRole.TEACHER));

		assertCode(() -> membershipService.grant(tenantId, teacher, Set.of(TenantRole.MANAGER)), ErrorCode.RESOURCE_CONFLICT);
		assertCode(() -> membershipService.grant(UUID.randomUUID(), ownerA, Set.of(TenantRole.OWNER)), ErrorCode.TENANT_NOT_FOUND);
		assertCode(() -> membershipService.grant(tenantId, UUID.randomUUID(), Set.of(TenantRole.OWNER)), ErrorCode.RESOURCE_NOT_FOUND);
		assertCode(() -> membershipService.grant(tenantId, ownerA, Set.of()), ErrorCode.VALIDATION_FAILED);
	}

	@Test
	@DisplayName("Cấp lại cho người từng bị thu hồi thì kích hoạt lại với role mới, không còn role cũ")
	void shouldReactivateRevokedMembershipWithNewRoles() {
		membershipService.grant(tenantId, teacher, Set.of(TenantRole.MANAGER));
		membershipService.revoke(tenantId, teacher);

		Membership again = membershipService.grant(tenantId, teacher, Set.of(TenantRole.TEACHER));

		assertThat(again.getStatus()).isEqualTo(MembershipStatus.ACTIVE);
		assertThat(roles(again)).containsExactly("TEACHER");
	}

	@Test
	@DisplayName("Thu hồi hai lần không lỗi (idempotent); đổi role của người đã bị thu hồi thì 404")
	void shouldBeIdempotentOnRevokeAndRejectRoleChangeAfterRevoke() {
		membershipService.grant(tenantId, teacher, Set.of(TenantRole.TEACHER));

		membershipService.revoke(tenantId, teacher);
		membershipService.revoke(tenantId, teacher);

		assertCode(() -> membershipService.replaceRoles(tenantId, teacher, Set.of(TenantRole.MANAGER)), ErrorCode.RESOURCE_NOT_FOUND);
	}

	@Test
	@DisplayName("Không được thu hồi hoặc bỏ role của OWNER cuối cùng")
	void shouldProtectLastOwner() {
		membershipService.grant(tenantId, ownerA, Set.of(TenantRole.OWNER));

		assertCode(() -> membershipService.revoke(tenantId, ownerA), ErrorCode.LAST_OWNER_REQUIRED);
		assertCode(() -> membershipService.replaceRoles(tenantId, ownerA, Set.of(TenantRole.TEACHER)), ErrorCode.LAST_OWNER_REQUIRED);
		// Vẫn đổi được nếu giữ OWNER.
		membershipService.replaceRoles(tenantId, ownerA, Set.of(TenantRole.OWNER, TenantRole.TEACHER));
	}

	@Test
	@DisplayName("Có OWNER thứ hai thì bỏ được OWNER đầu; OWNER bị thu hồi không được tính là còn OWNER")
	void shouldAllowRemovingOwnerWhenAnotherActiveOwnerExists() {
		membershipService.grant(tenantId, ownerA, Set.of(TenantRole.OWNER));
		membershipService.grant(tenantId, ownerB, Set.of(TenantRole.OWNER));

		membershipService.revoke(tenantId, ownerA);

		assertCode(() -> membershipService.revoke(tenantId, ownerB), ErrorCode.LAST_OWNER_REQUIRED);
	}

	@Test
	@DisplayName("Hai OWNER cùng bị thu hồi đồng thời: chỉ một lần thành công, tổ chức luôn còn ít nhất một OWNER")
	void shouldKeepAnOwnerWhenTwoOwnersAreRevokedConcurrently() throws Exception {
		ExecutorService pool = Executors.newFixedThreadPool(2);
		try {
			for (int round = 0; round < 5; round++) {
				TestPostgres.clearIdentityMemberships();
				membershipService.grant(tenantId, ownerA, Set.of(TenantRole.OWNER));
				membershipService.grant(tenantId, ownerB, Set.of(TenantRole.OWNER));

				CountDownLatch start = new CountDownLatch(1);
				Future<Boolean> first = pool.submit(revokeAfter(start, ownerA));
				Future<Boolean> second = pool.submit(revokeAfter(start, ownerB));
				start.countDown();

				int succeeded = (first.get() ? 1 : 0) + (second.get() ? 1 : 0);
				assertThat(succeeded).as("lần " + round).isEqualTo(1);
				assertThat(((Number) TestPostgres.scalar("""
						SELECT count(*) FROM platform.memberships m
						JOIN platform.membership_roles mr ON mr.membership_id = m.id
						WHERE m.tenant_id = ? AND m.status = 'ACTIVE' AND mr.role_code = 'OWNER'""", tenantId)).intValue())
						.as("lần " + round).isEqualTo(1);
			}
		}
		finally {
			pool.shutdownNow();
		}
	}

	// ---------- Audit (TASK-009) ----------

	@Test
	@DisplayName("Cấp, đổi role và thu hồi đều ghi audit với giá trị cũ/mới; thu hồi lần hai không ghi thừa")
	void shouldAuditMembershipChanges() throws SQLException {
		Membership membership = membershipService.grant(tenantId, ownerA, Set.of(TenantRole.OWNER));
		membershipService.grant(tenantId, ownerB, Set.of(TenantRole.OWNER));
		membershipService.replaceRoles(tenantId, ownerA, Set.of(TenantRole.OWNER, TenantRole.TEACHER));
		membershipService.revoke(tenantId, ownerA);
		membershipService.revoke(tenantId, ownerA);

		assertThat(auditCount("membership.granted")).isEqualTo(2);
		assertThat(TestPostgres.scalar("SELECT new_value FROM platform.audit_events WHERE action = 'membership.granted' AND target_id = ?",
				membership.getId())).isEqualTo("OWNER");
		assertThat(TestPostgres.scalar("SELECT old_value || ' > ' || new_value FROM platform.audit_events WHERE action = 'membership.roles_changed'"))
				.isEqualTo("OWNER > OWNER,TEACHER");
		assertThat(TestPostgres.scalar("SELECT old_value || ' > ' || new_value FROM platform.audit_events WHERE action = 'membership.revoked'"))
				.isEqualTo("ACTIVE > REVOKED");
		assertThat(auditCount("membership.revoked")).isEqualTo(1);
		assertThat(((Number) TestPostgres.scalar("SELECT count(*) FROM platform.audit_events WHERE tenant_id = ?", tenantId)).intValue())
				.isEqualTo(4);
	}

	@Test
	@DisplayName("Thao tác bị từ chối (OWNER cuối cùng) không để lại audit nào")
	void shouldNotAuditRejectedChange() throws SQLException {
		membershipService.grant(tenantId, ownerA, Set.of(TenantRole.OWNER));
		long before = ((Number) TestPostgres.scalar("SELECT count(*) FROM platform.audit_events")).longValue();

		assertCode(() -> membershipService.revoke(tenantId, ownerA), ErrorCode.LAST_OWNER_REQUIRED);
		assertCode(() -> membershipService.replaceRoles(tenantId, ownerA, Set.of(TenantRole.TEACHER)), ErrorCode.LAST_OWNER_REQUIRED);

		assertThat(((Number) TestPostgres.scalar("SELECT count(*) FROM platform.audit_events")).longValue()).isEqualTo(before);
	}

	private static int auditCount(String action) throws SQLException {
		return ((Number) TestPostgres.scalar("SELECT count(*) FROM platform.audit_events WHERE action = ?", action)).intValue();
	}

	private Callable<Boolean> revokeAfter(CountDownLatch start, UUID userId) {
		return () -> {
			start.await();
			try {
				membershipService.revoke(tenantId, userId);
				return true;
			}
			catch (ApiException ex) {
				assertThat(ex.getErrorCode()).isEqualTo(ErrorCode.LAST_OWNER_REQUIRED);
				return false;
			}
		};
	}

	private List<String> roles(Membership membership) {
		return membershipService.listMine(membership.getUserId()).stream()
				.filter(mine -> mine.tenantId().equals(membership.getTenantId()))
				.flatMap(mine -> mine.roles().stream())
				.sorted()
				.toList();
	}

	private static void assertCode(org.assertj.core.api.ThrowableAssert.ThrowingCallable call, ErrorCode expected) {
		assertThatThrownBy(call).isInstanceOfSatisfying(ApiException.class,
				e -> assertThat(e.getErrorCode()).isEqualTo(expected));
	}

}
