package com.classos.platform.tenant;

import static org.assertj.core.api.Assertions.assertThat;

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
import org.springframework.beans.factory.annotation.Value;

import com.classos.identity.account.UserService;
import com.classos.identity.membership.MembershipService;
import com.classos.identity.membership.TenantRole;
import com.classos.support.AbstractIntegrationTest;
import com.classos.support.RbacFixtures;
import com.classos.support.TestHttpClient;
import com.classos.support.TestHttpClient.Response;
import com.classos.support.TestPostgres;

/** Admin API quản lý tổ chức qua HTTP thật + PostgreSQL thật: quyền, tạo, danh sách, đổi trạng thái, audit, đồng thời. */
class TenantAdminIT extends AbstractIntegrationTest {

	private static final String PASSWORD = "mat-khau-dung-123";
	private static final String BASE = "/api/v1/platform/tenants";

	@Value("${local.server.port}")
	private int port;

	@Autowired
	private UserService userService;

	@Autowired
	private MembershipService membershipService;

	private UUID adminId;
	private UUID ownerId;

	@BeforeEach
	void setUp() throws Exception {
		TestPostgres.clearIdentity();
		TestPostgres.clearTenants();
		adminId = newUser("admin@example.com", null);
		RbacFixtures.grantPlatformAdmin(adminId);
		ownerId = newUser("chu@example.com", "0901234567");
		newUser("khac@example.com", null);
	}

	// ---------- Quyền ----------

	@Test
	@DisplayName("Chưa đăng nhập: mọi endpoint quản trị đều 401")
	void shouldRejectAnonymous() throws Exception {
		TestHttpClient anonymous = new TestHttpClient(port);
		anonymous.get("/api/v1/auth/csrf");

		assertThat(anonymous.get(BASE).status()).isEqualTo(401);
		assertThat(anonymous.get(BASE + "/" + UUID.randomUUID()).status()).isEqualTo(401);
		assertThat(anonymous.post(BASE, createBody("lop-a", "Lớp A", "chu@example.com")).status()).isEqualTo(401);
		assertThat(countTenants()).isZero();
	}

	@Test
	@DisplayName("Người dùng thường và cả OWNER của một tổ chức đều bị 403: quyền platform tách biệt quyền tenant")
	void shouldRejectNonPlatformAdmins() throws Exception {
		UUID tenant = RbacFixtures.createTenant("to-chuc-san-co", "ACTIVE");
		membershipService.grant(tenant, ownerId, Set.of(TenantRole.OWNER));

		for (String email : List.of("khac@example.com", "chu@example.com")) {
			TestHttpClient client = loggedIn(email);
			assertThat(client.get(BASE).status()).as(email).isEqualTo(403);
			assertThat(client.get(BASE + "/" + tenant).status()).as(email).isEqualTo(403);
			assertThat(client.post(BASE, createBody("lop-moi", "Lớp mới", "chu@example.com")).status()).as(email).isEqualTo(403);
			assertThat(client.post(BASE + "/" + tenant + "/suspend", reason("OTHER")).status()).as(email).isEqualTo(403);
		}
		assertThat(countTenants()).isEqualTo(1);
		assertThat(status(tenant)).isEqualTo("ACTIVE");
	}

	// ---------- Tạo ----------

	@Test
	@DisplayName("Tạo tổ chức: 201, PROVISIONING, chủ có membership OWNER, schema_name đúng định dạng và không lộ ra API")
	void shouldCreateTenantWithOwner() throws Exception {
		TestHttpClient admin = loggedIn("admin@example.com");

		Response response = admin.post(BASE, createBody("  Lop-Toan-Co-Lan ", "  Lớp Toán cô Lan ", "chu@example.com"));

		assertThat(response.status()).isEqualTo(201);
		assertThat(response.<String>json("$.slug")).isEqualTo("lop-toan-co-lan");
		assertThat(response.<String>json("$.name")).isEqualTo("Lớp Toán cô Lan");
		assertThat(response.<String>json("$.status")).isEqualTo("PROVISIONING");
		assertThat(response.<List<String>>json("$.owners[*].userId")).containsExactly(ownerId.toString());
		UUID id = UUID.fromString(response.json("$.id"));
		String schemaName = (String) TestPostgres.scalar("SELECT schema_name FROM platform.tenants WHERE id = ?", id);
		assertThat(response.body()).doesNotContain("schema").doesNotContain(schemaName);

		assertThat((String) TestPostgres.scalar("SELECT schema_name FROM platform.tenants WHERE id = ?", id))
				.matches("^tn[a-z0-9]{6}$");
		assertThat(((Number) TestPostgres.scalar(
				"SELECT count(*) FROM platform.memberships m JOIN platform.membership_roles r ON r.membership_id = m.id "
						+ "WHERE m.tenant_id = ? AND m.user_id = ? AND m.status = 'ACTIVE' AND r.role_code = 'OWNER'",
				id, ownerId)).intValue()).isEqualTo(1);
		// Chưa ACTIVE nên chủ chưa vào được dữ liệu tổ chức (provisioning là TASK-010).
		assertThat(loggedIn("chu@example.com").get("/api/v1/auth/memberships").<List<Object>>json("$")).isEmpty();
	}

	@Test
	@DisplayName("GET /auth/platform-access: quản trị platform nhận permission platform; tài khoản thường nhận danh sách rỗng; chưa đăng nhập 401")
	void shouldExposePlatformAccessOnlyToPlatformAdmin() throws Exception {
		Response admin = loggedIn("admin@example.com").get("/api/v1/auth/platform-access");
		assertThat(admin.status()).isEqualTo(200);
		assertThat(admin.<List<String>>json("$.permissions")).containsExactly("platform.access.manage", "platform.announcement.manage", "platform.audit.read",
				"platform.backup.manage", "platform.backup.read", "platform.billing.read", "platform.billing.record", "platform.billing.void",
				"platform.diagnostics.manage", "platform.diagnostics.read", "platform.owner.manage", "platform.settings.manage", "platform.subscription.manage",
				"platform.support.manage", "platform.support.read", "platform.system.read", "platform.tenant.manage", "platform.tenant.read",
				"platform.user.manage", "platform.user.read", "platform.user.recover");

		Response owner = loggedIn("chu@example.com").get("/api/v1/auth/platform-access");
		assertThat(owner.status()).isEqualTo(200);
		assertThat(owner.<List<String>>json("$.permissions")).isEmpty();

		TestHttpClient anonymous = new TestHttpClient(port);
		anonymous.get("/api/v1/auth/csrf");
		assertThat(anonymous.get("/api/v1/auth/platform-access").status()).isEqualTo(401);
	}

	@Test
	@DisplayName("Tạo tổ chức ghi audit tenant.created kèm người thực hiện và traceId; không chứa email/số điện thoại")
	void shouldAuditTenantCreation() throws Exception {
		Response response = loggedIn("admin@example.com").post(BASE, createBody("lop-audit", "Lớp audit", "0901234567"));
		assertThat(response.status()).isEqualTo(201);
		UUID id = UUID.fromString(response.json("$.id"));

		assertThat(TestPostgres.scalar("SELECT actor_user_id FROM platform.audit_events WHERE action = 'tenant.created' AND target_id = ?", id))
				.isEqualTo(adminId);
		assertThat(TestPostgres.scalar("SELECT new_value FROM platform.audit_events WHERE action = 'tenant.created' AND target_id = ?", id))
				.isEqualTo("PROVISIONING");
		assertThat(TestPostgres.scalar("SELECT trace_id FROM platform.audit_events WHERE action = 'tenant.created' AND target_id = ?", id))
				.isNotNull();
		assertThat(((Number) TestPostgres.scalar(
				"SELECT count(*) FROM platform.audit_events WHERE action = 'membership.granted' AND tenant_id = ?", id)).intValue())
				.isEqualTo(1);
		assertThat(((Number) TestPostgres.scalar(
				"SELECT count(*) FROM platform.audit_events WHERE new_value LIKE '%@%' OR new_value LIKE '%0901%' OR old_value LIKE '%@%'"))
				.intValue()).isZero();
	}

	@Test
	@DisplayName("Tìm chủ bằng số điện thoại (mọi cách viết) cũng được")
	void shouldResolveOwnerByPhone() throws Exception {
		Response response = loggedIn("admin@example.com").post(BASE, createBody("lop-sdt", "Lớp SDT", "+84 901 234 567"));

		assertThat(response.status()).isEqualTo(201);
		assertThat(response.<List<String>>json("$.owners[*].userId")).containsExactly(ownerId.toString());
	}

	@Test
	@DisplayName("Slug trùng: 409 SLUG_UNAVAILABLE, không để lại tenant hay membership nửa vời")
	void shouldRejectDuplicateSlugWithoutSideEffects() throws Exception {
		TestHttpClient admin = loggedIn("admin@example.com");
		assertThat(admin.post(BASE, createBody("lop-trung", "Lớp 1", "chu@example.com")).status()).isEqualTo(201);
		long memberships = countRows("platform.memberships");
		long audits = countChangeAudits();

		Response second = admin.post(BASE, createBody("LOP-TRUNG", "Lớp 2", "khac@example.com"));

		assertThat(second.status()).isEqualTo(409);
		assertThat(second.<String>json("$.code")).isEqualTo("SLUG_UNAVAILABLE");
		assertThat(countTenants()).isEqualTo(1);
		assertThat(countRows("platform.memberships")).isEqualTo(memberships);
		assertThat(countChangeAudits()).isEqualTo(audits);
	}

	@Test
	@DisplayName("Slug dành riêng hoặc sai định dạng bị từ chối; không tạo gì")
	void shouldRejectReservedAndMalformedSlug() throws Exception {
		TestHttpClient admin = loggedIn("admin@example.com");

		Response reserved = admin.post(BASE, createBody("admin", "Tên", "chu@example.com"));
		Response malformed = admin.post(BASE, createBody("Có Dấu!", "Tên", "chu@example.com"));

		assertThat(reserved.status()).isEqualTo(409);
		assertThat(reserved.<String>json("$.code")).isEqualTo("SLUG_UNAVAILABLE");
		assertThat(malformed.status()).isEqualTo(400);
		assertThat(malformed.<String>json("$.code")).isEqualTo("VALIDATION_FAILED");
		assertThat(countTenants()).isZero();
	}

	@Test
	@DisplayName("Chủ không tồn tại hoặc bị vô hiệu: 404, không tạo tổ chức")
	void shouldRejectUnknownOrDisabledOwner() throws Exception {
		TestHttpClient admin = loggedIn("admin@example.com");
		TestPostgres.execute("UPDATE platform.users SET status = 'DISABLED' WHERE email = 'khac@example.com'");

		Response unknown = admin.post(BASE, createBody("lop-x", "Lớp X", "khong.co@example.com"));
		Response disabled = admin.post(BASE, createBody("lop-y", "Lớp Y", "khac@example.com"));
		Response garbage = admin.post(BASE, createBody("lop-z", "Lớp Z", "không-phải-định-danh"));

		assertThat(unknown.status()).isEqualTo(404);
		assertThat(disabled.status()).isEqualTo(404);
		assertThat(garbage.status()).isEqualTo(404);
		assertThat(countTenants()).isZero();
		assertThat(countChangeAudits()).isZero();
	}

	@Test
	@DisplayName("Thiếu trường hoặc quá dài: 400 VALIDATION_FAILED")
	void shouldValidateCreateRequest() throws Exception {
		TestHttpClient admin = loggedIn("admin@example.com");

		assertThat(admin.post(BASE, "{}").status()).isEqualTo(400);
		assertThat(admin.post(BASE, createBody("lop-a", "   ", "chu@example.com")).status()).isEqualTo(400);
		assertThat(admin.post(BASE, createBody("lop-a", "x".repeat(101), "chu@example.com")).status()).isEqualTo(400);
		assertThat(admin.post(BASE, createBody("a".repeat(64), "Tên", "chu@example.com")).status()).isEqualTo(400);
		assertThat(countTenants()).isZero();
	}

	@Test
	@DisplayName("Bộ máy chủ không nhận schema_name hay status do client gửi: trường lạ bị bỏ qua")
	void shouldIgnoreClientSuppliedSchemaNameAndStatus() throws Exception {
		Response response = loggedIn("admin@example.com").post(BASE,
				"{\"slug\":\"lop-gia\",\"name\":\"Lớp giả\",\"ownerIdentifier\":\"chu@example.com\","
						+ "\"useExistingAccount\":true,\"schemaName\":\"tnhack01\",\"status\":\"ACTIVE\"}");

		assertThat(response.status()).isEqualTo(201);
		assertThat(response.<String>json("$.status")).isEqualTo("PROVISIONING");
		assertThat((String) TestPostgres.scalar("SELECT schema_name FROM platform.tenants WHERE slug = 'lop-gia'"))
				.isNotEqualTo("tnhack01");
	}

	@Test
	@DisplayName("Hai yêu cầu tạo cùng slug đồng thời: đúng một thành công, một 409, không có dữ liệu thừa")
	void shouldCreateExactlyOneWhenSameSlugRacing() throws Exception {
		TestHttpClient first = loggedIn("admin@example.com");
		TestHttpClient second = loggedIn("admin@example.com");

		List<Integer> statuses = race(
				() -> first.post(BASE, createBody("lop-dua", "Lớp đua 1", "chu@example.com")).status(),
				() -> second.post(BASE, createBody("lop-dua", "Lớp đua 2", "khac@example.com")).status());

		assertThat(statuses).containsExactlyInAnyOrder(201, 409);
		assertThat(countTenants()).isEqualTo(1);
		assertThat(countRows("platform.memberships")).isEqualTo(1);
	}

	// ---------- Danh sách và chi tiết ----------

	@Test
	@DisplayName("Danh sách có phân trang, lọc theo trạng thái, tổng số đúng; không lộ schema_name")
	void shouldListWithPagingAndStatusFilter() throws Exception {
		RbacFixtures.createTenant("lop-1", "ACTIVE");
		RbacFixtures.createTenant("lop-2", "ACTIVE");
		RbacFixtures.createTenant("lop-3", "SUSPENDED");
		TestHttpClient admin = loggedIn("admin@example.com");

		Response all = admin.get(BASE + "?page=0&size=2");
		Response page2 = admin.get(BASE + "?page=1&size=2");
		Response active = admin.get(BASE + "?status=ACTIVE");

		assertThat(all.status()).isEqualTo(200);
		assertThat(all.<List<Object>>json("$.items")).hasSize(2);
		assertThat(all.<Integer>json("$.totalItems")).isEqualTo(3);
		assertThat(all.<Integer>json("$.size")).isEqualTo(2);
		assertThat(page2.<List<Object>>json("$.items")).hasSize(1);
		assertThat(active.<Integer>json("$.totalItems")).isEqualTo(2);
		assertThat(active.<List<String>>json("$.items[*].status")).containsOnly("ACTIVE");
		assertThat(all.body()).doesNotContain("schemaName").doesNotContain("schema_name");
	}

	@Test
	@DisplayName("Tham số danh sách sai: 400 (size quá lớn, page âm, status lạ)")
	void shouldRejectBadListParameters() throws Exception {
		TestHttpClient admin = loggedIn("admin@example.com");

		assertThat(admin.get(BASE + "?size=101").status()).isEqualTo(400);
		assertThat(admin.get(BASE + "?size=0").status()).isEqualTo(400);
		assertThat(admin.get(BASE + "?page=-1").status()).isEqualTo(400);
		Response badStatus = admin.get(BASE + "?status=KHONG_CO");
		assertThat(badStatus.status()).isEqualTo(400);
		assertThat(badStatus.<String>json("$.code")).isNotNull();
	}

	@Test
	@DisplayName("Chi tiết: có chủ đang hoạt động; id lạ 404; id sai định dạng 400")
	void shouldShowDetail() throws Exception {
		TestHttpClient admin = loggedIn("admin@example.com");
		UUID id = UUID.fromString(admin.post(BASE, createBody("lop-ct", "Lớp chi tiết", "chu@example.com")).json("$.id"));

		Response detail = admin.get(BASE + "/" + id);

		assertThat(detail.status()).isEqualTo(200);
		assertThat(detail.<String>json("$.slug")).isEqualTo("lop-ct");
		assertThat(detail.<List<String>>json("$.owners[*].displayName")).hasSize(1);
		assertThat(detail.body()).doesNotContain("chu@example.com").doesNotContain("0901234567");
		assertThat(admin.get(BASE + "/" + UUID.randomUUID()).status()).isEqualTo(404);
		assertThat(admin.get(BASE + "/khong-phai-uuid").status()).isEqualTo(400);
	}

	// ---------- Đổi trạng thái ----------

	@Test
	@DisplayName("Tạm khóa → mở lại → lưu trữ: đúng trạng thái, mỗi bước một audit có lý do và trạng thái cũ/mới")
	void shouldChangeStatusAndAudit() throws Exception {
		UUID tenant = RbacFixtures.createTenant("lop-doi", "ACTIVE");
		TestHttpClient admin = loggedIn("admin@example.com");

		Response suspended = admin.post(BASE + "/" + tenant + "/suspend", reason("NON_PAYMENT"));
		assertThat(suspended.status()).isEqualTo(200);
		assertThat(suspended.<String>json("$.status")).isEqualTo("SUSPENDED");
		Response reactivated = admin.post(BASE + "/" + tenant + "/reactivate", reason("OTHER"));
		assertThat(reactivated.<String>json("$.status")).isEqualTo("ACTIVE");
		Response archived = admin.post(BASE + "/" + tenant + "/archive", reason("REQUESTED_BY_OWNER"));
		assertThat(archived.<String>json("$.status")).isEqualTo("ARCHIVED");

		assertThat(status(tenant)).isEqualTo("ARCHIVED");
		assertThat(audit(tenant, "tenant.suspended")).containsExactly("ACTIVE", "SUSPENDED", "NON_PAYMENT");
		assertThat(audit(tenant, "tenant.reactivated")).containsExactly("SUSPENDED", "ACTIVE", "OTHER");
		assertThat(audit(tenant, "tenant.archived")).containsExactly("ACTIVE", "ARCHIVED", "REQUESTED_BY_OWNER");
		assertThat(TestPostgres.scalar("SELECT actor_user_id FROM platform.audit_events WHERE action = 'tenant.archived'"))
				.isEqualTo(adminId);
	}

	@Test
	@DisplayName("Chuyển trạng thái sai bảng: 409 và không ghi audit; ARCHIVED là điểm cuối")
	void shouldRejectInvalidTransitions() throws Exception {
		UUID active = RbacFixtures.createTenant("lop-hd", "ACTIVE");
		UUID provisioning = RbacFixtures.createTenant("lop-cho", "PROVISIONING");
		UUID archived = RbacFixtures.createTenant("lop-luu", "ARCHIVED");
		TestHttpClient admin = loggedIn("admin@example.com");

		assertThat(admin.post(BASE + "/" + active + "/reactivate", reason("OTHER")).status()).isEqualTo(409);
		assertThat(admin.post(BASE + "/" + provisioning + "/suspend", reason("OTHER")).status()).isEqualTo(409);
		assertThat(admin.post(BASE + "/" + provisioning + "/archive", reason("OTHER")).status()).isEqualTo(409);
		for (String action : List.of("suspend", "reactivate", "archive")) {
			assertThat(admin.post(BASE + "/" + archived + "/" + action, reason("OTHER")).status()).as(action).isEqualTo(409);
		}
		assertThat(status(active)).isEqualTo("ACTIVE");
		assertThat(status(provisioning)).isEqualTo("PROVISIONING");
		assertThat(status(archived)).isEqualTo("ARCHIVED");
		assertThat(countChangeAudits()).isZero();
	}

	@Test
	@DisplayName("Lý do bắt buộc và chỉ nhận mã cố định (không văn bản tự do): thiếu/lạ → 400, trạng thái không đổi")
	void shouldRequireFixedReasonCode() throws Exception {
		UUID tenant = RbacFixtures.createTenant("lop-ly-do", "ACTIVE");
		TestHttpClient admin = loggedIn("admin@example.com");

		assertThat(admin.post(BASE + "/" + tenant + "/suspend", "{}").status()).isEqualTo(400);
		assertThat(admin.post(BASE + "/" + tenant + "/suspend", "{\"reason\":\"Khách ơi, nợ tiền quá lâu rồi\"}").status())
				.isEqualTo(400);
		assertThat(status(tenant)).isEqualTo("ACTIVE");
		assertThat(countChangeAudits()).isZero();
	}

	@Test
	@DisplayName("Tổ chức không tồn tại: đổi trạng thái 404")
	void shouldReturn404WhenChangingUnknownTenant() throws Exception {
		assertThat(loggedIn("admin@example.com").post(BASE + "/" + UUID.randomUUID() + "/suspend", reason("OTHER")).status())
				.isEqualTo(404);
	}

	@Test
	@DisplayName("Tạm khóa có hiệu lực ngay: thành viên mất quyền vào tổ chức (403 TENANT_UNAVAILABLE), mở lại thì vào lại được")
	void shouldBlockMembersWhileSuspended() throws Exception {
		UUID tenant = RbacFixtures.createTenant("lop-khoa", "ACTIVE");
		membershipService.grant(tenant, ownerId, Set.of(TenantRole.OWNER));
		TestHttpClient admin = loggedIn("admin@example.com");
		TestHttpClient owner = loggedIn("chu@example.com");
		String studentsPath = "/api/v1/tenants/" + tenant + "/probe/students";
		int before = owner.get(studentsPath).status();

		admin.post(BASE + "/" + tenant + "/suspend", reason("POLICY_VIOLATION"));
		Response during = owner.get(studentsPath);
		admin.post(BASE + "/" + tenant + "/reactivate", reason("OTHER"));
		int after = owner.get(studentsPath).status();

		assertThat(before).isEqualTo(200);
		assertThat(during.status()).isEqualTo(403);
		assertThat(during.<String>json("$.code")).isEqualTo("TENANT_UNAVAILABLE");
		assertThat(after).isEqualTo(200);
	}

	@Test
	@DisplayName("Hai thao tác đổi trạng thái đồng thời trên cùng tổ chức: đúng một thắng, audit đúng một dòng")
	void shouldLetOnlyOneConcurrentStatusChangeWin() throws Exception {
		for (int round = 0; round < 5; round++) {
			TestPostgres.clearTenants();
			UUID tenant = RbacFixtures.createTenant("lop-dua-" + round, "ACTIVE");
			TestHttpClient first = loggedIn("admin@example.com");
			TestHttpClient second = loggedIn("admin@example.com");

			List<Integer> statuses = race(
					() -> first.post(BASE + "/" + tenant + "/suspend", reason("NON_PAYMENT")).status(),
					// Cùng một chuyển trạng thái: chạy đè hay nối tiếp thì cũng chỉ một lần hợp lệ.
					// (Tạm khóa rồi lưu trữ nối tiếp nhau là hợp lệ cả hai, nên không dùng cặp đó.)
					() -> second.post(BASE + "/" + tenant + "/suspend", reason("OTHER")).status());

			assertThat(statuses).as("vòng %d", round).containsExactlyInAnyOrder(200, 409);
			assertThat(countChangeAudits()).as("vòng %d", round).isEqualTo(1);
		}
	}

	// ---------- Tạo schema (TASK-010) ----------

	@Test
	@DisplayName("Tạo tổ chức kèm job PENDING; chi tiết hiển thị tình trạng tạo schema (không có tên schema)")
	void shouldShowProvisioningStateInDetail() throws Exception {
		TestHttpClient admin = loggedIn("admin@example.com");

		Response created = admin.post(BASE, createBody("lop-job", "Lớp job", "chu@example.com"));

		assertThat(created.status()).isEqualTo(201);
		assertThat(created.<String>json("$.provisioning.status")).isEqualTo("PENDING");
		assertThat(created.<Integer>json("$.provisioning.attempts")).isEqualTo(0);
		assertThat(created.<Object>json("$.provisioning.errorCode")).isNull();
		UUID id = UUID.fromString(created.json("$.id"));
		assertThat(admin.get(BASE + "/" + id).<String>json("$.provisioning.status")).isEqualTo("PENDING");
		assertThat(countRows("platform.provision_jobs")).isEqualTo(1);
	}

	@Test
	@DisplayName("retry-provision: chỉ khi FAILED (200, về PROVISIONING, job mới); trạng thái khác 409; không phải platform admin 403")
	void shouldRetryProvisioningOnlyWhenFailed() throws Exception {
		TestHttpClient admin = loggedIn("admin@example.com");
		UUID failed = RbacFixtures.createTenant("lop-hong", "FAILED");
		TestPostgres.execute("INSERT INTO platform.provision_jobs (tenant_id, status, attempts, error_code, finished_at) VALUES (?, 'FAILED', 1, 'MIGRATION_FAILED', now())", failed);
		UUID active = RbacFixtures.createTenant("lop-on", "ACTIVE");
		UUID provisioning = RbacFixtures.createTenant("lop-dang-tao", "PROVISIONING");

		Response forbidden = loggedIn("khac@example.com").post(BASE + "/" + failed + "/retry-provision", "{}");
		Response conflictActive = admin.post(BASE + "/" + active + "/retry-provision", "{}");
		Response conflictProvisioning = admin.post(BASE + "/" + provisioning + "/retry-provision", "{}");
		Response missing = admin.post(BASE + "/" + UUID.randomUUID() + "/retry-provision", "{}");
		Response ok = admin.post(BASE + "/" + failed + "/retry-provision", "{}");
		Response again = admin.post(BASE + "/" + failed + "/retry-provision", "{}");

		assertThat(forbidden.status()).isEqualTo(403);
		assertThat(conflictActive.status()).isEqualTo(409);
		assertThat(conflictProvisioning.status()).isEqualTo(409);
		assertThat(missing.status()).isEqualTo(404);
		assertThat(ok.status()).isEqualTo(200);
		assertThat(ok.<String>json("$.status")).isEqualTo("PROVISIONING");
		assertThat(ok.<String>json("$.provisioning.status")).isEqualTo("PENDING");
		assertThat(again.status()).isEqualTo(409);
		assertThat(status(failed)).isEqualTo("PROVISIONING");
		assertThat(((Number) TestPostgres.scalar("SELECT count(*) FROM platform.provision_jobs WHERE tenant_id = ?", failed)).intValue()).isEqualTo(2);
		assertThat(((Number) TestPostgres.scalar("SELECT count(*) FROM platform.audit_events WHERE action = 'tenant.provision_retried' AND target_id = ?", failed)).intValue())
				.isEqualTo(1);
	}

	@Test
	@DisplayName("Hai retry-provision đồng thời: đúng một thành công, chỉ một job mới")
	void shouldCreateOnlyOneJobWhenRetryRacing() throws Exception {
		UUID failed = RbacFixtures.createTenant("lop-hong-dua", "FAILED");
		TestHttpClient first = loggedIn("admin@example.com");
		TestHttpClient second = loggedIn("admin@example.com");

		List<Integer> statuses = race(
				() -> first.post(BASE + "/" + failed + "/retry-provision", "{}").status(),
				() -> second.post(BASE + "/" + failed + "/retry-provision", "{}").status());

		assertThat(statuses).containsExactlyInAnyOrder(200, 409);
		assertThat(countRows("platform.provision_jobs")).isEqualTo(1);
	}

	// ---------- Tiện ích ----------

	private UUID newUser(String email, String phone) {
		return userService.createUser(email, phone, "Người dùng thử", PASSWORD).getId();
	}

	private TestHttpClient loggedIn(String email) throws Exception {
		TestHttpClient client = new TestHttpClient(port);
		client.get("/api/v1/auth/csrf");
		Response login = client.post("/api/v1/auth/login",
				"{\"identifier\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}");
		assertThat(login.status()).isEqualTo(200);
		return client;
	}

	private static String createBody(String slug, String name, String owner) {
		return "{\"slug\":\"" + slug + "\",\"name\":\"" + name + "\",\"ownerIdentifier\":\"" + owner + "\",\"useExistingAccount\":true}";
	}

	private static String reason(String code) {
		return "{\"reason\":\"" + code + "\"}";
	}

	private static long countTenants() throws SQLException {
		return countRows("platform.tenants");
	}

	private static long countRows(String table) throws SQLException {
		return ((Number) TestPostgres.scalar("SELECT count(*) FROM " + table)).longValue();
	}

	private static String status(UUID tenant) throws SQLException {
		return (String) TestPostgres.scalar("SELECT status FROM platform.tenants WHERE id = ?", tenant);
	}

	private static List<String> audit(UUID tenant, String action) throws SQLException {
		return List.of(
				(String) TestPostgres.scalar("SELECT old_value FROM platform.audit_events WHERE action = ? AND target_id = ?", action, tenant),
				(String) TestPostgres.scalar("SELECT new_value FROM platform.audit_events WHERE action = ? AND target_id = ?", action, tenant),
				(String) TestPostgres.scalar("SELECT reason FROM platform.audit_events WHERE action = ? AND target_id = ?", action, tenant));
	}

	/** Chạy hai việc cùng lúc (chờ nhau ở cổng xuất phát) rồi trả hai kết quả. */
	private static List<Integer> race(Callable<Integer> a, Callable<Integer> b) throws Exception {
		ExecutorService executor = Executors.newFixedThreadPool(2);
		try {
			CountDownLatch ready = new CountDownLatch(2);
			CountDownLatch go = new CountDownLatch(1);
			Future<Integer> fa = executor.submit(() -> {
				ready.countDown();
				go.await();
				return a.call();
			});
			Future<Integer> fb = executor.submit(() -> {
				ready.countDown();
				go.await();
				return b.call();
			});
			ready.await();
			go.countDown();
			return List.of(fa.get(), fb.get());
		}
		finally {
			executor.shutdownNow();
		}
	}

	/** Không tính sự kiện đăng nhập: các test chỉ quan tâm thao tác có làm thay đổi gì hay không. */
	private static long countChangeAudits() throws SQLException {
		return ((Number) TestPostgres.scalar("SELECT count(*) FROM platform.audit_events WHERE action NOT LIKE 'user.login%'")).longValue();
	}

}
