package com.classos.platform;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.SQLException;
import java.util.List;
import java.util.Set;
import java.util.UUID;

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

/** PA-05 qua HTTP thật + PostgreSQL thật: ghi sự kiện đăng nhập và xem nhật ký. */
class AuditLogIT extends AbstractIntegrationTest {

	private static final String PASSWORD = "mat-khau-dung-123";
	private static final String WRONG = "mat-khau-sai-999";
	private static final String BASE = "/api/v1/platform/audit-events";

	@Value("${local.server.port}")
	private int port;

	@Autowired
	private UserService userService;

	@Autowired
	private MembershipService membershipService;

	private UUID adminId;
	private UUID userId;
	private TestHttpClient admin;

	@BeforeEach
	void setUp() throws Exception {
		TestPostgres.clearIdentity();
		TestPostgres.clearTenants();
		adminId = userService.createUser("admin@example.com", null, "Quản trị", PASSWORD).getId();
		RbacFixtures.grantPlatformAdmin(adminId);
		userId = userService.createUser("co.lan@example.com", null, "Cô Lan", PASSWORD).getId();
		admin = client();
		assertThat(login(admin, "admin@example.com", PASSWORD).status()).isEqualTo(200);
	}

	@Test
	@DisplayName("Chỉ quản trị platform xem được; không có đường sửa hay xóa")
	void shouldBeReadOnlyAndAdminOnly() throws Exception {
		TestHttpClient other = client();
		login(other, "co.lan@example.com", PASSWORD);

		assertThat(other.get(BASE).status()).isEqualTo(403);
		assertThat(client().get(BASE).status()).isEqualTo(401);
		assertThat(admin.get(BASE).status()).isEqualTo(200);
		assertThat(admin.post(BASE, "{}").status()).isGreaterThanOrEqualTo(400).isLessThan(500);
	}

	@Test
	@DisplayName("Đăng nhập đúng, sai, bị khóa tạm được ghi; định danh lạ và lúc đang khóa thì không; không lộ mật khẩu")
	void shouldRecordSignInEvents() throws Exception {
		for (int attempt = 0; attempt < 7; attempt++) {
			assertThat(login(client(), "co.lan@example.com", WRONG).status()).isEqualTo(401);
		}
		login(client(), "khong.ton.tai@example.com", WRONG);

		assertThat(count("user.login_failed", userId)).isEqualTo(5);
		assertThat(count("user.login_locked", userId)).isEqualTo(1);
		assertThat(count("user.login_succeeded", adminId)).isEqualTo(1);
		assertThat(number("SELECT count(*) FROM platform.audit_events WHERE action LIKE 'user.login%'")).isEqualTo(7);

		Response log = admin.get(BASE + "?category=SIGN_IN&userId=" + userId);
		assertThat(log.<Integer>json("$.totalItems")).isEqualTo(6);
		assertThat(log.<List<String>>json("$.items[*].subjectName")).containsOnly("Cô Lan");
		assertThat(log.body()).doesNotContain(WRONG).doesNotContain(PASSWORD).doesNotContain("example.com")
				.doesNotContainIgnoringCase("token").doesNotContainIgnoringCase("hash");
	}

	@Test
	@DisplayName("Lọc theo nhóm, hành động, người, tổ chức, ngày; phân trang; tham số sai bị từ chối")
	void shouldFilterAndPage() throws Exception {
		UUID tenant = RbacFixtures.createTenant("lop-co-lan", "ACTIVE");
		membershipService.grant(tenant, userId, Set.of(TenantRole.OWNER));
		TestPostgres.execute("INSERT INTO platform.audit_events (occurred_at, action, target_type, target_id) "
				+ "SELECT timestamptz '2026-01-10 16:59:00+00' - make_interval(mins => n), 'tenant.updated', 'tenant', uuidv7() "
				+ "FROM generate_series(0, 104) n");

		assertThat(admin.get(BASE + "?category=CHANGES").<List<String>>json("$.items[*].action"))
				.noneMatch(action -> action.startsWith("user.login"));
		Response byTenant = admin.get(BASE + "?tenantId=" + tenant);
		assertThat(byTenant.<List<String>>json("$.items[*].action")).containsExactly("membership.granted");
		assertThat(byTenant.<String>json("$.items[0].subjectName")).isEqualTo("Cô Lan");
		assertThat(byTenant.<String>json("$.items[0].tenantName")).isNotBlank();
		assertThat(byTenant.<String>json("$.items[0].newValue")).isEqualTo("OWNER");
		assertThat(admin.get(BASE + "?userId=" + userId).<List<String>>json("$.items[*].action")).contains("membership.granted");

		Response last = admin.get(BASE + "?action=tenant.updated&size=100&page=1");
		assertThat(last.<Integer>json("$.totalItems")).isEqualTo(105);
		assertThat(last.<List<Object>>json("$.items")).hasSize(5);
		// 16:59 UTC ngày 10 là 23:59 ngày 10 giờ Việt Nam.
		assertThat(admin.get(BASE + "?from=2026-01-10&to=2026-01-10").<Integer>json("$.totalItems")).isEqualTo(105);
		assertThat(admin.get(BASE + "?from=2026-01-11&to=2026-01-11").<Integer>json("$.totalItems")).isZero();

		for (String bad : List.of("size=101", "page=-1", "action=khong.co", "category=KHAC", "from=2026-02-02&to=2026-01-01",
				"from=hom-qua", "userId=abc")) {
			assertThat(admin.get(BASE + "?" + bad).status()).as(bad).isEqualTo(400);
		}
	}

	private TestHttpClient client() throws Exception {
		TestHttpClient client = new TestHttpClient(port);
		client.get("/api/v1/auth/csrf");
		return client;
	}

	private static Response login(TestHttpClient client, String email, String password) throws Exception {
		return client.post("/api/v1/auth/login", "{\"identifier\":\"" + email + "\",\"password\":\"" + password + "\"}");
	}

	private static int count(String action, UUID target) throws SQLException {
		return ((Number) TestPostgres.scalar("SELECT count(*) FROM platform.audit_events WHERE action = ? AND target_id = ?", action, target))
				.intValue();
	}

	private static int number(String sql) throws SQLException {
		return ((Number) TestPostgres.scalar(sql)).intValue();
	}

}
