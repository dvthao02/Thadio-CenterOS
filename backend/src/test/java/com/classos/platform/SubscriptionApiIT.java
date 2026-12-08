package com.classos.platform;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;

import com.classos.identity.account.UserService;
import com.classos.support.AbstractTenantIT;
import com.classos.support.RbacFixtures;
import com.classos.support.TestHttpClient;
import com.classos.support.TestHttpClient.Response;
import com.classos.support.TestPostgres;

/** TASK-025 (M10): gói dịch vụ, thuê bao dùng thử 30 ngày, kích hoạt thủ công, hạn mức học viên theo gói và cách ly giữa tổ chức. */
class SubscriptionApiIT extends AbstractTenantIT {

	private static final String PASSWORD = "mat-khau-dung-123";
	private static final LocalDate TODAY = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));

	@Value("${local.server.port}")
	private int port;

	@Autowired
	private UserService userService;

	private ProvisionedTenant a;
	private ProvisionedTenant b;
	private TestHttpClient admin;
	private TestHttpClient ownerA;

	@BeforeEach
	void setUp() throws Exception {
		TestPostgres.clearIdentity();
		TestPostgres.clearTenants();
		UUID adminId = userService.createUser("admin@example.com", null, "Quản trị", PASSWORD).getId();
		RbacFixtures.grantPlatformAdmin(adminId);
		a = provisionTenant("to-chuc-a", "chu.a@example.com");
		b = provisionTenant("to-chuc-b", "chu.b@example.com");
		admin = loggedIn("admin@example.com");
		ownerA = loggedIn("chu.a@example.com");
	}

	@Test
	@DisplayName("Đăng ký gói: lọc theo trạng thái, mốc sắp hết hạn 14 ngày, bỏ trung tâm lưu trữ, phân trang trên 100; chỉ quản trị")
	void shouldListSubscriptionsAcrossTenants() throws Exception {
		String base = "/api/v1/platform/subscriptions";
		assertThat(ownerA.get(base).status()).isEqualTo(403);
		assertThat(new TestHttpClient(port).get(base).status()).isEqualTo(401);
		assertThat(admin.get(base + "?state=KHAC").status()).isEqualTo(400);
		assertThat(admin.get(base + "?size=101").status()).isEqualTo(400);

		endsOn(a.id(), TODAY.plusDays(13));
		endsOn(b.id(), TODAY.plusDays(14));
		Response expiring = admin.get(base + "?state=EXPIRING");
		assertThat(expiring.<List<String>>json("$.items[*].slug")).containsExactly("to-chuc-a");
		assertThat(expiring.<Integer>json("$.items[0].daysLeft")).isEqualTo(14);
		assertThat(admin.get(base + "?state=TRIAL").<List<String>>json("$.items[*].slug")).containsExactly("to-chuc-a", "to-chuc-b");

		endsOn(a.id(), TODAY);
		endsOn(b.id(), TODAY.minusDays(1));
		assertThat(admin.get(base + "?state=EXPIRING").<Integer>json("$.items[0].daysLeft")).isEqualTo(1);
		Response expired = admin.get(base + "?state=EXPIRED");
		assertThat(expired.<List<String>>json("$.items[*].slug")).containsExactly("to-chuc-b");
		assertThat((Object) expired.json("$.items[0].daysLeft")).isNull();

		TestPostgres.execute("UPDATE platform.tenants SET contact_name = 'Chị Hạnh', contact_phone = '0905 111 222' WHERE id = ?", a.id());
		Response contact = admin.get(base + "?state=EXPIRING");
		assertThat(contact.<String>json("$.items[0].contactName")).isEqualTo("Chị Hạnh");
		assertThat(contact.<String>json("$.items[0].contactPhone")).isEqualTo("0905 111 222");

		for (int index = 0; index < 105; index++) {
			RbacFixtures.createTenant("khong-goi-" + index, "ACTIVE");
		}
		Response none = admin.get(base + "?state=NONE&size=100&page=1");
		assertThat(none.<Integer>json("$.totalItems")).isEqualTo(105);
		assertThat(none.<List<Object>>json("$.items")).hasSize(5);
		TestPostgres.execute("UPDATE platform.tenants SET status = 'ARCHIVED' WHERE id = ?", b.id());
		assertThat(admin.get(base + "?state=EXPIRED").<Integer>json("$.totalItems")).isZero();
		assertThat(admin.get(base).<Integer>json("$.totalItems")).isEqualTo(106);
	}

	@Test
	@DisplayName("Dashboard: số khớp danh sách đã lọc, năm mục gần hết hạn nhất, bỏ trung tâm lưu trữ; chỉ quản trị")
	void shouldSummariseForDashboard() throws Exception {
		String url = "/api/v1/platform/dashboard";
		assertThat(ownerA.get(url).status()).isEqualTo(403);
		assertThat(new TestHttpClient(port).get(url).status()).isEqualTo(401);

		endsOn(a.id(), TODAY.plusDays(3));
		endsOn(b.id(), TODAY.minusDays(1));
		RbacFixtures.createTenant("tam-khoa", "SUSPENDED");
		RbacFixtures.createTenant("tao-loi", "FAILED");
		RbacFixtures.createTenant("da-luu-tru", "ARCHIVED");
		TestPostgres.execute("UPDATE platform.tenants SET created_at = now() - interval '31 days' WHERE id = ?", b.id());

		Response summary = admin.get(url);

		assertThat(summary.status()).isEqualTo(200);
		assertThat(summary.<Integer>json("$.tenants.active")).isEqualTo(2);
		assertThat(summary.<Integer>json("$.tenants.suspended")).isEqualTo(1);
		assertThat(summary.<Integer>json("$.tenants.failed")).isEqualTo(1);
		assertThat(summary.<Integer>json("$.tenants.provisioning")).isZero();
		assertThat(summary.<Integer>json("$.tenants.createdLast30Days")).isEqualTo(3);
		for (String[] pair : new String[][] { { "trial", "TRIAL" }, { "active", "ACTIVE" }, { "expiring", "EXPIRING" }, { "expired", "EXPIRED" } }) {
			Integer listed = admin.get("/api/v1/platform/subscriptions?state=" + pair[1]).json("$.totalItems");
			assertThat(summary.<Integer>json("$.subscriptions." + pair[0])).as(pair[1]).isEqualTo(listed);
		}
		assertThat(summary.<Integer>json("$.subscriptions.expiring")).isEqualTo(1);
		assertThat(summary.<Integer>json("$.subscriptions.expired")).isEqualTo(1);
		assertThat(summary.<List<String>>json("$.upcoming[*].slug")).containsExactly("to-chuc-a");
	}

	private static void endsOn(UUID tenantId, LocalDate date) throws java.sql.SQLException {
		TestPostgres.execute("UPDATE platform.subscriptions SET started_on = ?, ends_on = ? WHERE tenant_id = ? AND status IN ('TRIAL', 'ACTIVE')",
				TODAY.minusDays(40), date, tenantId);
	}

	@Test
	@DisplayName("Danh sách gói: bốn gói theo thứ tự, giá là chuỗi số nguyên đồng; chỉ quản trị platform xem được")
	void shouldListPlans() throws Exception {
		Response plans = admin.get("/api/v1/platform/plans");
		assertThat(plans.status()).isEqualTo(200);
		assertThat(plans.<List<String>>json("$[*].code")).containsExactly("FREE", "TEACHER", "CENTER", "ENTERPRISE");
		assertThat(plans.<List<Object>>json("$[*].monthlyPrice")).containsExactly("0", "99000", "399000", "1490000");
		assertThat(plans.<Integer>json("$[0].studentLimit")).isEqualTo(20);
		assertThat((Object) plans.json("$[3].studentLimit")).isNull();
		assertThat(ownerA.get("/api/v1/platform/plans").status()).isEqualTo(403);
		TestHttpClient anonymous = new TestHttpClient(port);
		assertThat(anonymous.get("/api/v1/platform/plans").status()).isEqualTo(401);
	}

	@Test
	@DisplayName("Tổ chức mới tự có thuê bao dùng thử 30 ngày gói CENTER (cùng transaction với đăng ký, có audit); chủ tổ chức thấy còn bao nhiêu ngày")
	void shouldStartTrialOnRegistration() throws Exception {
		Response view = admin.get(sub(a));
		assertThat(view.status()).isEqualTo(200);
		assertThat(view.<String>json("$.subscription.status")).isEqualTo("TRIAL");
		assertThat(view.<String>json("$.subscription.planCode")).isEqualTo("CENTER");
		assertThat(view.<String>json("$.subscription.endsOn")).isEqualTo(TODAY.plusDays(30).toString());
		assertThat(view.<String>json("$.effective.state")).isEqualTo("TRIAL");
		assertThat(view.<Integer>json("$.effective.studentLimit")).isEqualTo(300);
		assertThat(((Number) TestPostgres.scalar("SELECT count(*) FROM platform.audit_events WHERE action = 'subscription.changed' AND tenant_id = ?", a.id())).intValue()).isEqualTo(1);

		Response usage = ownerA.get(tenantSub(a));
		assertThat(usage.status()).isEqualTo(200);
		assertThat(usage.<String>json("$.state")).isEqualTo("TRIAL");
		assertThat(usage.<Integer>json("$.daysLeft")).isEqualTo(30);
		assertThat(usage.<Integer>json("$.studentLimit")).isEqualTo(300);
		assertThat(usage.<Integer>json("$.activeStudents")).isZero();
		assertThat(admin.get(sub(b)).<String>json("$.subscription.endsOn")).isEqualTo(TODAY.plusDays(30).toString());
		assertThat(admin.get("/api/v1/platform/tenants/" + UUID.randomUUID() + "/subscription").status()).isEqualTo(404);
	}

	@Test
	@DisplayName("Kích hoạt thủ công: thay thuê bao sống bằng thuê bao mới (cái cũ ENDED), có audit cũ→mới; chỉ platform admin có quyền ghi")
	void shouldActivateManually() throws Exception {
		Response activated = admin.put(sub(a), "{\"planCode\":\"ENTERPRISE\",\"status\":\"ACTIVE\",\"note\":\"Đã nhận chuyển khoản\"}");
		assertThat(activated.status()).isEqualTo(200);
		assertThat(activated.<String>json("$.subscription.planCode")).isEqualTo("ENTERPRISE");
		assertThat(activated.<String>json("$.subscription.status")).isEqualTo("ACTIVE");
		assertThat((Object) activated.json("$.subscription.endsOn")).isNull();
		assertThat((Object) activated.json("$.effective.studentLimit")).isNull();
		assertThat(activated.<List<String>>json("$.history[*].status")).containsExactly("ACTIVE", "ENDED");
		assertThat(ownerA.get(tenantSub(a)).<String>json("$.planName")).isEqualTo("Doanh nghiệp");

		Response renewed = admin.put(sub(a), "{\"planCode\":\"TEACHER\",\"status\":\"ACTIVE\",\"endsOn\":\"" + TODAY.plusDays(60) + "\"}");
		assertThat(renewed.status()).isEqualTo(200);
		assertThat(renewed.<Integer>json("$.effective.studentLimit")).isEqualTo(60);
		assertThat(((Number) TestPostgres.scalar("SELECT count(*) FROM platform.subscriptions WHERE tenant_id = ? AND status IN ('TRIAL','ACTIVE')", a.id())).intValue()).isEqualTo(1);
		assertThat(((Number) TestPostgres.scalar("SELECT count(*) FROM platform.audit_events WHERE action = 'subscription.changed' AND tenant_id = ? AND old_value LIKE 'ACTIVE:ENTERPRISE%'", a.id())).intValue()).isEqualTo(1);

		assertThat(ownerA.put(sub(a), "{\"planCode\":\"ENTERPRISE\",\"status\":\"ACTIVE\"}").status()).isEqualTo(403);
		assertThat(ownerA.post(sub(a) + "/cancel", "{}").status()).isEqualTo(403);
		assertThat(ownerA.get(sub(a)).status()).isEqualTo(403);
		// Tổ chức khác không bị ảnh hưởng.
		assertThat(admin.get(sub(b)).<String>json("$.subscription.planCode")).isEqualTo("CENTER");
	}

	@Test
	@DisplayName("Dữ liệu sai: gói lạ, dùng thử thiếu/quá hạn/quá 90 ngày, hết hạn ở quá khứ, trạng thái lạ; tổ chức không tồn tại 404; tổ chức đã lưu trữ 409")
	void shouldValidateSubscription() throws Exception {
		assertThat(admin.put(sub(a), "{\"planCode\":\"KHONG_CO\",\"status\":\"ACTIVE\"}").status()).isEqualTo(400);
		assertThat(admin.put(sub(a), "{\"planCode\":\"center\",\"status\":\"ACTIVE\"}").status()).isEqualTo(400);
		assertThat(admin.put(sub(a), "{\"planCode\":\"CENTER\",\"status\":\"TRIAL\"}").status()).isEqualTo(400);
		assertThat(admin.put(sub(a), "{\"planCode\":\"CENTER\",\"status\":\"TRIAL\",\"endsOn\":\"" + TODAY.minusDays(1) + "\"}").status()).isEqualTo(400);
		assertThat(admin.put(sub(a), "{\"planCode\":\"CENTER\",\"status\":\"TRIAL\",\"endsOn\":\"" + TODAY.plusDays(91) + "\"}").status()).isEqualTo(400);
		assertThat(admin.put(sub(a), "{\"planCode\":\"CENTER\",\"status\":\"ACTIVE\",\"endsOn\":\"" + TODAY.minusDays(1) + "\"}").status()).isEqualTo(400);
		assertThat(admin.put(sub(a), "{\"planCode\":\"CENTER\",\"status\":\"CANCELLED\"}").status()).isEqualTo(400);
		assertThat(admin.put(sub(a), "{\"planCode\":\"CENTER\",\"status\":\"ACTIVE\",\"note\":\"" + "x".repeat(501) + "\"}").status()).isEqualTo(400);
		assertThat(admin.put("/api/v1/platform/tenants/" + UUID.randomUUID() + "/subscription", "{\"planCode\":\"CENTER\",\"status\":\"ACTIVE\"}").status()).isEqualTo(404);
		assertThat(admin.post("/api/v1/platform/tenants/" + b.id() + "/suspend", "{\"reason\":\"OTHER\"}").status()).isEqualTo(200);
		assertThat(admin.post("/api/v1/platform/tenants/" + b.id() + "/archive", "{\"reason\":\"OTHER\"}").status()).isEqualTo(200);
		assertThat(admin.put(sub(b), "{\"planCode\":\"CENTER\",\"status\":\"ACTIVE\"}").status()).isEqualTo(409);
		assertThat(admin.get(sub(a)).<String>json("$.subscription.status")).isEqualTo("TRIAL");
	}

	@Test
	@DisplayName("Hết hạn là trạng thái suy ra từ ngày: dùng thử quá hạn (EXPIRED) hoặc bị ngừng (NONE) thì về hạn mức gói miễn phí (20); dữ liệu không mất; ngừng hai lần 409")
	void shouldFallBackToFreeWhenExpiredOrCancelled() throws Exception {
		TestPostgres.execute("UPDATE platform.subscriptions SET started_on = ?, ends_on = ? WHERE tenant_id = ?", TODAY.minusDays(40), TODAY.minusDays(1), a.id());
		Response expired = admin.get(sub(a));
		assertThat(expired.<String>json("$.effective.state")).isEqualTo("EXPIRED");
		assertThat(expired.<String>json("$.effective.planCode")).isEqualTo("FREE");
		assertThat(expired.<Integer>json("$.effective.studentLimit")).isEqualTo(20);
		assertThat(ownerA.get(tenantSub(a)).<String>json("$.state")).isEqualTo("EXPIRED");
		assertThat((Object) ownerA.get(tenantSub(a)).json("$.daysLeft")).isNull();

		// Hết hạn đúng ngày cuối vẫn còn hiệu lực.
		TestPostgres.execute("UPDATE platform.subscriptions SET ends_on = ? WHERE tenant_id = ?", TODAY, a.id());
		assertThat(admin.get(sub(a)).<String>json("$.effective.state")).isEqualTo("TRIAL");

		Response cancelled = admin.post(sub(a) + "/cancel", "{}");
		assertThat(cancelled.status()).isEqualTo(200);
		assertThat((Object) cancelled.json("$.subscription")).isNull();
		assertThat(cancelled.<String>json("$.effective.state")).isEqualTo("NONE");
		assertThat(cancelled.<Integer>json("$.effective.studentLimit")).isEqualTo(20);
		assertThat(admin.post(sub(a) + "/cancel", "{}").status()).isEqualTo(409);
		assertThat(((Number) TestPostgres.scalar("SELECT count(*) FROM platform.audit_events WHERE action = 'subscription.cancelled' AND tenant_id = ?", a.id())).intValue()).isEqualTo(1);

		// Kích hoạt lại sau khi ngừng.
		assertThat(admin.put(sub(a), "{\"planCode\":\"CENTER\",\"status\":\"ACTIVE\"}").status()).isEqualTo(200);
		assertThat(admin.get(sub(a)).<String>json("$.effective.state")).isEqualTo("ACTIVE");
	}

	@Test
	@DisplayName("Hạn mức học viên theo gói: đủ hạn mức thì thêm/khôi phục/nhập CSV bị 409 PLAN_LIMIT_REACHED và không ghi gì; lưu trữ bớt hoặc nâng gói thì thêm được; tổ chức khác không bị ảnh hưởng")
	void shouldEnforceStudentLimit() throws Exception {
		assertThat(admin.put(sub(a), "{\"planCode\":\"FREE\",\"status\":\"ACTIVE\"}").status()).isEqualTo(200);
		String last = null;
		for (int i = 1; i <= 20; i++) {
			Response created = ownerA.post(students(a), "{\"fullName\":\"Học viên " + i + "\"}");
			assertThat(created.status()).as("học viên " + i).isEqualTo(201);
			last = created.json("$.id");
		}
		assertThat(ownerA.get(tenantSub(a)).<Integer>json("$.activeStudents")).isEqualTo(20);
		Response over = ownerA.post(students(a), "{\"fullName\":\"Học viên 21\"}");
		assertThat(over.status()).isEqualTo(409);
		assertThat(over.<String>json("$.code")).isEqualTo("PLAN_LIMIT_REACHED");
		assertThat(over.<String>json("$.detail")).contains("20");

		Response csv = ownerA.postRaw(base(a) + "/imports/students", "Họ và tên\nNgười mới 1\nNgười mới 2\n".getBytes(java.nio.charset.StandardCharsets.UTF_8), "text/csv");
		assertThat(csv.status()).isEqualTo(409);
		assertThat(csv.<String>json("$.code")).isEqualTo("PLAN_LIMIT_REACHED");
		assertThat(studentCount(a)).isEqualTo(20);

		// Lưu trữ một học viên thì còn chỗ cho một học viên; khôi phục khi đã đầy bị chặn.
		assertThat(ownerA.post(students(a) + "/" + last + "/archive", "{}").status()).isEqualTo(200);
		assertThat(ownerA.post(students(a), "{\"fullName\":\"Học viên thay thế\"}").status()).isEqualTo(201);
		assertThat(ownerA.post(students(a) + "/" + last + "/restore", "{}").status()).isEqualTo(409);
		assertThat(ownerA.postRaw(base(a) + "/imports/students/preview", "Họ và tên\nXem trước\n".getBytes(java.nio.charset.StandardCharsets.UTF_8), "text/csv").status()).isEqualTo(200);

		// Nâng gói thì thêm được ngay.
		assertThat(admin.put(sub(a), "{\"planCode\":\"TEACHER\",\"status\":\"ACTIVE\"}").status()).isEqualTo(200);
		assertThat(ownerA.post(students(a) + "/" + last + "/restore", "{}").status()).isEqualTo(200);
		assertThat(ownerA.postRaw(base(a) + "/imports/students", "Họ và tên\nNgười mới 1\nNgười mới 2\n".getBytes(java.nio.charset.StandardCharsets.UTF_8), "text/csv").status()).isEqualTo(200);

		// Gói đủ lớn thì tổ chức khác (dùng thử CENTER, 300) không bị giới hạn bởi gói FREE của A.
		TestHttpClient ownerB = loggedIn("chu.b@example.com");
		for (int i = 1; i <= 25; i++) {
			assertThat(ownerB.post(students(b), "{\"fullName\":\"B " + i + "\"}").status()).isEqualTo(201);
		}
	}

	@Test
	@DisplayName("Hai lần kích hoạt đồng thời cho cùng tổ chức: luôn đúng một thuê bao sống, không lỗi 5xx")
	void shouldKeepSingleLiveSubscriptionUnderConcurrency() throws Exception {
		TestHttpClient admin2 = loggedIn("admin@example.com");
		ExecutorService pool = Executors.newFixedThreadPool(2);
		try {
			List<Callable<Integer>> calls = List.of(
					() -> admin.put(sub(a), "{\"planCode\":\"TEACHER\",\"status\":\"ACTIVE\"}").status(),
					() -> admin2.put(sub(a), "{\"planCode\":\"CENTER\",\"status\":\"ACTIVE\"}").status());
			for (Future<Integer> future : pool.invokeAll(calls)) {
				assertThat(future.get()).isIn(200, 409);
			}
		}
		finally {
			pool.shutdownNow();
		}
		assertThat(((Number) TestPostgres.scalar("SELECT count(*) FROM platform.subscriptions WHERE tenant_id = ? AND status IN ('TRIAL','ACTIVE')", a.id())).intValue()).isEqualTo(1);
	}

	@Test
	@DisplayName("DB tự bảo vệ: một thuê bao sống mỗi tổ chức, dùng thử phải có ngày hết hạn, gói lạ bị chặn; runtime chỉ sửa được giá và hạn mức gói (Cài đặt), không thêm/xóa/đổi mã gói, không đổi gói của thuê bao")
	void shouldEnforceConstraintsInDatabase() throws Exception {
		String insert = "INSERT INTO platform.subscriptions (tenant_id, plan_code, status, started_on, ends_on) VALUES ('" + a.id() + "', '%s', '%s', current_date, %s)";
		assertSqlRejected(String.format(insert, "CENTER", "ACTIVE", "NULL"));
		assertSqlRejected(String.format(insert, "CENTER", "TRIAL", "NULL"));
		assertSqlRejected(String.format(insert, "KHONG_CO", "ENDED", "NULL"));
		assertSqlRejected(String.format(insert, "CENTER", "EXPIRED", "NULL"));
		assertSqlRejected(String.format(insert, "CENTER", "ENDED", "current_date - 1"));
		TestPostgres.execute(String.format(insert, "CENTER", "ENDED", "NULL"));

		try (Connection connection = TestPostgres.connect(TestPostgres.PLATFORM_USER, TestPostgres.PLATFORM_PW); java.sql.Statement statement = connection.createStatement()) {
			assertThatThrownBy(() -> statement.execute("UPDATE platform.subscriptions SET plan_code = 'FREE'")).isInstanceOf(SQLException.class);
			assertThatThrownBy(() -> statement.execute("DELETE FROM platform.subscriptions")).isInstanceOf(SQLException.class);
			assertThatThrownBy(() -> statement.execute("UPDATE platform.plans SET code = 'KHAC' WHERE code = 'FREE'")).isInstanceOf(SQLException.class);
			assertThatThrownBy(() -> statement.execute("UPDATE platform.plans SET name = 'Khác'")).isInstanceOf(SQLException.class);
			assertThatThrownBy(() -> statement.execute("INSERT INTO platform.plans (code, name, monthly_price, sort_order) VALUES ('MOI', 'Mới', 0, 9)")).isInstanceOf(SQLException.class);
			assertThatThrownBy(() -> statement.execute("DELETE FROM platform.plans")).isInstanceOf(SQLException.class);
		}
	}

	// ---------- Hỗ trợ ----------

	private void assertSqlRejected(String sql) {
		assertThatThrownBy(() -> TestPostgres.execute(sql)).as(sql).isInstanceOf(SQLException.class);
	}

	private int studentCount(ProvisionedTenant tenant) throws SQLException {
		return ((Number) TestPostgres.scalar("SELECT count(*) FROM \"" + tenant.schema() + "\".students")).intValue();
	}

	private TestHttpClient loggedIn(String email) throws Exception {
		TestHttpClient client = new TestHttpClient(port);
		client.get("/api/v1/auth/csrf");
		Response login = client.post("/api/v1/auth/login", "{\"identifier\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}");
		assertThat(login.status()).isEqualTo(200);
		return client;
	}

	private static String sub(ProvisionedTenant tenant) {
		return "/api/v1/platform/tenants/" + tenant.id() + "/subscription";
	}

	private static String base(ProvisionedTenant tenant) {
		return "/api/v1/tenants/" + tenant.id();
	}

	private static String tenantSub(ProvisionedTenant tenant) {
		return base(tenant) + "/subscription";
	}

	private static String students(ProvisionedTenant tenant) {
		return base(tenant) + "/students";
	}

}
