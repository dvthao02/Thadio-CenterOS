package com.classos.platform;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.YearMonth;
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

/** Thanh toán thuê bao ClassOS: ghi thu gia hạn gói, hủy khoản ghi sai, chống ghi trùng, chỉ quản trị platform. */
class SaasPaymentApiIT extends AbstractTenantIT {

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
	@DisplayName("Ghi thu cùng gói đang dùng thử thì nối tiếp ngày còn lại; ghi tiếp thì nối tiếp nữa; xem trước khớp kết quả; có audit")
	void shouldExtendSamePlan() throws Exception {
		LocalDate trialEnd = TODAY.plusDays(30);
		Response preview = admin.get(preview(a, "CENTER", 2));
		assertThat(preview.status()).isEqualTo(200);
		assertThat(preview.<String>json("$.newEndsOn")).isEqualTo(trialEnd.plusMonths(2).toString());
		assertThat(preview.<String>json("$.suggestedAmount")).isEqualTo("798000");
		assertThat(preview.<Boolean>json("$.keepsRemainingDays")).isTrue();

		Response first = record(a, "khoa-lan-mot", "CENTER", 2, "798000");
		assertThat(first.status()).isEqualTo(201);
		assertThat(first.<String>json("$.endsOn")).isEqualTo(trialEnd.plusMonths(2).toString());
		assertThat(first.<String>json("$.amount")).isEqualTo("798000");
		assertThat(first.<String>json("$.receivedOn")).isEqualTo(TODAY.toString());
		assertThat(first.<String>json("$.recordedByName")).isEqualTo("Quản trị");

		Response second = record(a, "khoa-lan-hai", "CENTER", 1, "399000");
		assertThat(second.<String>json("$.endsOn")).isEqualTo(trialEnd.plusMonths(2).plusMonths(1).toString());
		Response view = admin.get(sub(a));
		assertThat(view.<String>json("$.effective.state")).isEqualTo("ACTIVE");
		assertThat(view.<String>json("$.effective.endsOn")).isEqualTo(trialEnd.plusMonths(2).plusMonths(1).toString());
		assertThat(count("SELECT count(*) FROM platform.audit_events WHERE action = 'saas_payment.recorded' AND tenant_id = ?", a.id())).isEqualTo(2);
		assertThat(admin.get(sub(b)).<String>json("$.effective.state")).isEqualTo("TRIAL");
	}

	@Test
	@DisplayName("Đổi gói hoặc gói đã hết hạn thì tính từ hôm nay, và báo rõ khi bỏ mất ngày còn lại")
	void shouldStartFromTodayWhenPlanChangesOrExpired() throws Exception {
		Response preview = admin.get(preview(a, "TEACHER", 1));
		assertThat(preview.<Boolean>json("$.keepsRemainingDays")).isFalse();
		assertThat(preview.<String>json("$.newEndsOn")).isEqualTo(TODAY.minusDays(1).plusMonths(1).toString());

		TestPostgres.execute("UPDATE platform.subscriptions SET started_on = ?, ends_on = ? WHERE tenant_id = ?", TODAY.minusDays(40), TODAY.minusDays(5), b.id());
		assertThat(admin.get(preview(b, "CENTER", 1)).<Boolean>json("$.keepsRemainingDays")).isTrue();
		Response renewed = record(b, "khoa-het-han", "CENTER", 1, "399000");
		assertThat(renewed.<String>json("$.endsOn")).isEqualTo(TODAY.minusDays(1).plusMonths(1).toString());
	}

	@Test
	@DisplayName("Gửi lại cùng khóa trả bản ghi cũ, không gia hạn thêm; cùng khóa khác nội dung 409; đồng thời cũng chỉ một khoản")
	void shouldNotRecordTwice() throws Exception {
		assertThat(record(a, "khoa-trung-lap", "CENTER", 1, "399000").status()).isEqualTo(201);
		Response replay = record(a, "khoa-trung-lap", "CENTER", 1, "399000");
		assertThat(replay.status()).isEqualTo(200);
		Response reused = record(a, "khoa-trung-lap", "CENTER", 2, "798000");
		assertThat(reused.status()).isEqualTo(409);
		assertThat(reused.<String>json("$.code")).isEqualTo("IDEMPOTENCY_KEY_REUSED");
		assertThat(record(b, "khoa-trung-lap", "CENTER", 1, "399000").status()).isEqualTo(409);

		ExecutorService pool = Executors.newFixedThreadPool(4);
		try {
			List<Callable<Integer>> calls = java.util.Collections.nCopies(4, () -> record(b, "khoa-dong-thoi", "CENTER", 1, "399000").status());
			List<Integer> statuses = pool.invokeAll(calls).stream().map(SaasPaymentApiIT::result).toList();
			assertThat(statuses).containsExactlyInAnyOrder(201, 200, 200, 200);
		}
		finally {
			pool.shutdown();
		}
		assertThat(count("SELECT count(*) FROM platform.saas_payments WHERE tenant_id = ?", b.id())).isEqualTo(1);
		assertThat(admin.get(sub(b)).<String>json("$.effective.endsOn")).isEqualTo(TODAY.plusDays(30).plusMonths(1).toString());
	}

	@Test
	@DisplayName("Hủy khoản ghi sai trả về đúng gói trước đó; phải hủy khoản mới nhất trước; hủy hai lần 409; không xóa dòng")
	void shouldVoidAndRestore() throws Exception {
		String first = record(a, "khoa-lan-mot", "CENTER", 1, "399000").json("$.id");
		String second = record(a, "khoa-lan-hai", "ENTERPRISE", 1, "1490000").json("$.id");

		assertThat(voidPayment(first, "WRONG_AMOUNT").status()).isEqualTo(409);

		Response undone = voidPayment(second, "WRONG_CENTER");
		assertThat(undone.status()).isEqualTo(200);
		assertThat(undone.<Boolean>json("$.subscriptionRestored")).isTrue();
		assertThat(undone.<String>json("$.payment.status")).isEqualTo("VOIDED");
		assertThat(undone.<String>json("$.payment.voidReason")).isEqualTo("WRONG_CENTER");
		Response view = admin.get(sub(a));
		assertThat(view.<String>json("$.effective.planCode")).isEqualTo("CENTER");
		assertThat(view.<String>json("$.effective.endsOn")).isEqualTo(TODAY.plusDays(30).plusMonths(1).toString());
		assertThat(voidPayment(second, "OTHER").status()).isEqualTo(409);

		assertThat(voidPayment(first, "DUPLICATE").<Boolean>json("$.subscriptionRestored")).isTrue();
		Response original = admin.get(sub(a));
		assertThat(original.<String>json("$.effective.state")).isEqualTo("TRIAL");
		assertThat(original.<String>json("$.effective.endsOn")).isEqualTo(TODAY.plusDays(30).toString());
		assertThat(count("SELECT count(*) FROM platform.saas_payments WHERE tenant_id = ?", a.id())).isEqualTo(2);
		assertThat(count("SELECT count(*) FROM platform.audit_events WHERE action = 'saas_payment.voided' AND tenant_id = ?", a.id())).isEqualTo(2);
	}

	@Test
	@DisplayName("Gói đã đổi tay sau khi ghi thu thì hủy khoản thu không đụng vào gói, và nói rõ")
	void shouldNotOverwriteManualChangeWhenVoiding() throws Exception {
		String id = record(a, "khoa-lan-mot", "CENTER", 1, "399000").json("$.id");
		assertThat(admin.put(sub(a), "{\"planCode\":\"ENTERPRISE\",\"status\":\"ACTIVE\"}").status()).isEqualTo(200);

		Response undone = voidPayment(id, "REFUNDED");

		assertThat(undone.<Boolean>json("$.subscriptionRestored")).isFalse();
		assertThat(admin.get(sub(a)).<String>json("$.effective.planCode")).isEqualTo("ENTERPRISE");
	}

	@Test
	@DisplayName("Danh sách: mới nhất trước, lọc theo trung tâm và tháng, tổng chỉ tính khoản còn hiệu lực")
	void shouldListWithTotal() throws Exception {
		record(a, "khoa-lan-mot", "CENTER", 1, "399000");
		String wrong = record(b, "khoa-lan-hai", "TEACHER", 1, "99000").json("$.id");
		String latest = record(b, "khoa-lan-bon", "TEACHER", 1, "99000").json("$.id");
		LocalDate lastMonth = TODAY.minusMonths(2);
		assertThat(admin.postWithHeader(payments(a), body("CENTER", 1, "399000", lastMonth), "Idempotency-Key", "khoa-thang-cu").status()).isEqualTo(201);
		assertThat(voidPayment(wrong, "OTHER").status()).isEqualTo(409);

		Response all = admin.get("/api/v1/platform/payments");
		assertThat(all.<Integer>json("$.totalItems")).isEqualTo(4);
		assertThat(all.<String>json("$.totalAmount")).isEqualTo("996000");
		assertThat(all.<String>json("$.items[0].receivedOn")).isEqualTo(lastMonth.toString());
		Response month = admin.get("/api/v1/platform/payments?month=" + YearMonth.from(TODAY));
		assertThat(month.<Integer>json("$.totalItems")).isEqualTo(3);
		assertThat(month.<String>json("$.totalAmount")).isEqualTo("597000");
		Response onlyB = admin.get("/api/v1/platform/payments?tenantId=" + b.id() + "&size=1");
		assertThat(onlyB.<Integer>json("$.totalItems")).isEqualTo(2);
		assertThat(onlyB.<String>json("$.totalAmount")).isEqualTo("198000");
		assertThat(onlyB.<List<Object>>json("$.items")).hasSize(1);
		assertThat(voidPayment(latest, "DUPLICATE").status()).isEqualTo(200);
		Response afterVoid = admin.get("/api/v1/platform/payments?tenantId=" + b.id());
		assertThat(afterVoid.<Integer>json("$.totalItems")).isEqualTo(2);
		assertThat(afterVoid.<String>json("$.totalAmount")).isEqualTo("99000");
		assertThat(admin.get("/api/v1/platform/payments?month=2026-13").status()).isEqualTo(400);
		assertThat(admin.get("/api/v1/platform/payments?size=101").status()).isEqualTo(400);
	}

	@Test
	@DisplayName("Chỉ quản trị platform; dữ liệu sai 400; trung tâm lạ 404, đã lưu trữ 409; runtime không xóa được khoản thu")
	void shouldGuard() throws Exception {
		assertThat(ownerA.get("/api/v1/platform/payments").status()).isEqualTo(403);
		assertThat(ownerA.get(preview(a, "CENTER", 1)).status()).isEqualTo(403);
		assertThat(ownerA.postWithHeader(payments(a), body("CENTER", 1, "399000", null), "Idempotency-Key", "khoa-cua-chu").status()).isEqualTo(403);
		assertThat(new TestHttpClient(port).get("/api/v1/platform/payments").status()).isEqualTo(401);

		assertThat(admin.post(payments(a), body("CENTER", 1, "399000", null)).status()).isEqualTo(400);
		assertThat(record(a, "khoa-goi-free", "FREE", 1, "1000").status()).isEqualTo(400);
		assertThat(record(a, "khoa-goi-la-1", "KHONG_CO", 1, "1000").status()).isEqualTo(400);
		assertThat(record(a, "khoa-thang-37", "CENTER", 37, "1000").status()).isEqualTo(400);
		assertThat(record(a, "khoa-tien-am-1", "CENTER", 1, "-1").status()).isEqualTo(400);
		assertThat(record(a, "khoa-tien-le-1", "CENTER", 1, "1000.5").status()).isEqualTo(400);
		assertThat(admin.postWithHeader(payments(a), body("CENTER", 1, "399000", TODAY.plusDays(1)), "Idempotency-Key", "khoa-mai-sau").status()).isEqualTo(400);
		assertThat(admin.postWithHeader("/api/v1/platform/tenants/" + UUID.randomUUID() + "/payments", body("CENTER", 1, "399000", null),
				"Idempotency-Key", "khoa-khong-ai").status()).isEqualTo(404);
		assertThat(voidPayment(UUID.randomUUID().toString(), "OTHER").status()).isEqualTo(404);
		assertThat(admin.post("/api/v1/platform/tenants/" + b.id() + "/suspend", "{\"reason\":\"OTHER\"}").status()).isEqualTo(200);
		assertThat(record(b, "khoa-tam-khoa", "CENTER", 1, "399000").status()).isEqualTo(201);
		assertThat(admin.post("/api/v1/platform/tenants/" + b.id() + "/archive", "{\"reason\":\"OTHER\"}").status()).isEqualTo(200);
		assertThat(record(b, "khoa-luu-tru", "CENTER", 1, "399000").status()).isEqualTo(409);
		assertThat(count("SELECT count(*) FROM platform.saas_payments WHERE tenant_id = ?", a.id())).isZero();

		try (Connection runtime = TestPostgres.connect(TestPostgres.PLATFORM_USER, TestPostgres.PLATFORM_PW);
				java.sql.Statement statement = runtime.createStatement()) {
			assertThatThrownBy(() -> statement.executeUpdate("DELETE FROM platform.saas_payments")).isInstanceOf(SQLException.class)
					.hasMessageContaining("permission denied");
			assertThatThrownBy(() -> statement.executeUpdate("UPDATE platform.saas_payments SET amount = 1")).isInstanceOf(SQLException.class)
					.hasMessageContaining("permission denied");
		}
	}

	private static int result(Future<Integer> future) {
		try {
			return future.get();
		}
		catch (Exception failed) {
			throw new IllegalStateException(failed);
		}
	}

	private static int count(String sql, Object... args) throws SQLException {
		return ((Number) TestPostgres.scalar(sql, args)).intValue();
	}

	private Response record(ProvisionedTenant tenant, String key, String plan, int months, String amount) throws Exception {
		return admin.postWithHeader(payments(tenant), body(plan, months, amount, null), "Idempotency-Key", key);
	}

	private Response voidPayment(String id, String reason) throws Exception {
		return admin.post("/api/v1/platform/payments/" + id + "/void", "{\"reason\":\"" + reason + "\"}");
	}

	private static String body(String plan, int months, String amount, LocalDate receivedOn) {
		return "{\"planCode\":\"" + plan + "\",\"months\":" + months + ",\"amount\":\"" + amount + "\",\"method\":\"BANK_TRANSFER\""
				+ (receivedOn == null ? "" : ",\"receivedOn\":\"" + receivedOn + "\"") + "}";
	}

	private static String payments(ProvisionedTenant tenant) {
		return "/api/v1/platform/tenants/" + tenant.id() + "/payments";
	}

	private static String preview(ProvisionedTenant tenant, String plan, int months) {
		return payments(tenant) + "/preview?planCode=" + plan + "&months=" + months;
	}

	private static String sub(ProvisionedTenant tenant) {
		return "/api/v1/platform/tenants/" + tenant.id() + "/subscription";
	}

	private TestHttpClient loggedIn(String identifier) throws Exception {
		TestHttpClient client = new TestHttpClient(port);
		client.get("/api/v1/auth/csrf");
		assertThat(client.post("/api/v1/auth/login", "{\"identifier\":\"" + identifier + "\",\"password\":\"" + PASSWORD + "\"}").status()).isEqualTo(200);
		return client;
	}

}
