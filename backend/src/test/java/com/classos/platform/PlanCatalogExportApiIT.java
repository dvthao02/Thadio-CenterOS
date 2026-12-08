package com.classos.platform;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.SQLException;
import java.util.UUID;

import org.junit.jupiter.api.AfterEach;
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

/** Thêm/ngừng bán gói, giảm giá có lưu giá niêm yết, phiếu thu và xuất CSV. */
class PlanCatalogExportApiIT extends AbstractTenantIT {

	private static final String PASSWORD = "mat-khau-dung-123";
	private static final String NEW_PLAN = "PILOT_PLUS";

	@Value("${local.server.port}")
	private int port;

	@Autowired
	private UserService userService;

	private ProvisionedTenant a;
	private ProvisionedTenant b;
	private TestHttpClient admin;

	@BeforeEach
	void setUp() throws Exception {
		TestPostgres.clearIdentity();
		TestPostgres.clearTenants();
		UUID adminId = userService.createUser("admin@example.com", null, "Quản trị", PASSWORD).getId();
		RbacFixtures.grantPlatformAdmin(adminId);
		a = provisionTenant("to-chuc-a", "chu.a@example.com");
		b = provisionTenant("to-chuc-b", "chu.b@example.com");
		admin = loggedIn("admin@example.com");
	}

	/** Danh mục gói dùng chung mọi test: bỏ gói tạo thêm sau khi đã dọn các khoản tham chiếu tới nó. */
	@AfterEach
	void removeCreatedPlan() throws SQLException {
		TestPostgres.clearTenants();
		TestPostgres.execute("DELETE FROM platform.plans WHERE code = ?", NEW_PLAN);
	}

	@Test
	@DisplayName("Tạo gói rồi ngừng bán: trung tâm đang dùng vẫn gia hạn được, trung tâm khác không chọn mới được")
	void shouldCreateAndStopSelling() throws Exception {
		assertThat(createPlan("500000").status()).isEqualTo(201);
		assertThat(createPlan("500000").status()).isEqualTo(409);
		assertThat(record(a, "khoa-mua-goi", NEW_PLAN, 1, "500000").status()).isEqualTo(201);

		Response stopped = admin.put("/api/v1/platform/plans/" + NEW_PLAN,
				"{\"studentLimit\":100,\"monthlyPrice\":500000,\"version\":0,\"name\":\"Pilot cu\",\"isActive\":false}");
		assertThat(stopped.status()).isEqualTo(200);
		assertThat(stopped.<Boolean>json("$.isActive")).isFalse();
		assertThat(stopped.<String>json("$.name")).isEqualTo("Pilot cu");

		assertThat(record(a, "khoa-gia-han", NEW_PLAN, 1, "500000").status()).isEqualTo(201);
		assertThat(record(b, "khoa-mua-moi", NEW_PLAN, 1, "500000").status()).isEqualTo(400);
		assertThat(admin.get(preview(b, NEW_PLAN, 1, 0)).status()).isEqualTo(400);
		assertThat(admin.put(sub(b), "{\"planCode\":\"" + NEW_PLAN + "\",\"status\":\"ACTIVE\"}").status()).isEqualTo(400);
		assertThat(admin.put(sub(a), "{\"planCode\":\"" + NEW_PLAN + "\",\"status\":\"ACTIVE\"}").status()).isEqualTo(200);
		assertThat(admin.put("/api/v1/platform/settings",
				"{\"trialDays\":30,\"trialPlanCode\":\"" + NEW_PLAN + "\",\"expiringDays\":14,\"version\":0}").status()).isEqualTo(400);
		assertThat(((Number) TestPostgres.scalar("SELECT count(*) FROM platform.audit_events WHERE action = 'plan.created'")).intValue()).isEqualTo(1);
	}

	@Test
	@DisplayName("Gói miễn phí và gói đang dùng thử không ngừng được; gói mới phải có giá; chỉ quản trị platform")
	void shouldGuardPlanRules() throws Exception {
		assertThat(admin.put("/api/v1/platform/plans/FREE", "{\"studentLimit\":20,\"monthlyPrice\":0,\"version\":0,\"isActive\":false}").status()).isEqualTo(400);
		assertThat(admin.put("/api/v1/platform/plans/CENTER", "{\"studentLimit\":300,\"monthlyPrice\":399000,\"version\":0,\"isActive\":false}").status()).isEqualTo(400);
		assertThat(createPlan("0").status()).isEqualTo(400);
		assertThat(loggedIn("chu.a@example.com").post("/api/v1/platform/plans", planBody("500000")).status()).isEqualTo(403);
	}

	@Test
	@DisplayName("Giảm giá: gợi ý số tiền sau giảm, khoản thu giữ giá niêm yết lúc đó, đổi giá gói không làm đổi phiếu cũ")
	void shouldKeepListPriceForDiscount() throws Exception {
		Response preview = admin.get(preview(a, "CENTER", 2, 10));
		assertThat(preview.<String>json("$.listAmount")).isEqualTo("798000");
		assertThat(preview.<String>json("$.suggestedAmount")).isEqualTo("718200");
		assertThat(admin.get(preview(a, "CENTER", 2, 100)).status()).isEqualTo(400);

		String id = record(a, "khoa-giam-gia", "CENTER", 2, "718200").json("$.id");
		Response receipt = admin.get("/api/v1/platform/payments/" + id);
		assertThat(receipt.status()).isEqualTo(200);
		assertThat(receipt.<String>json("$.listAmount")).isEqualTo("798000");
		assertThat(receipt.<String>json("$.amount")).isEqualTo("718200");
		assertThat(receipt.<String>json("$.code")).matches("PT-[0-9A-F]{8}");
		assertThat(admin.get("/api/v1/platform/payments/" + UUID.randomUUID()).status()).isEqualTo(404);
		assertThat(loggedIn("chu.a@example.com").get("/api/v1/platform/payments/" + id).status()).isEqualTo(403);
	}

	@Test
	@DisplayName("Xuất CSV khoản thu và trung tâm: tệp đính kèm không cache, đúng bộ lọc, có nhật ký, chỉ quản trị platform")
	void shouldExportCsv() throws Exception {
		assertThat(record(a, "khoa-xuat-csv", "CENTER", 1, "399000").status()).isEqualTo(201);

		Response payments = admin.get("/api/v1/platform/payments.csv");
		assertThat(payments.status()).isEqualTo(200);
		assertThat(payments.headers().firstValue("Content-Type").orElseThrow()).startsWith("text/csv");
		assertThat(payments.headers().firstValue("Content-Disposition").orElseThrow()).contains("attachment");
		assertThat(payments.headers().firstValue("Cache-Control").orElseThrow()).contains("no-store");
		assertThat(payments.body()).contains("Mã phiếu").contains("Tổ chức to-chuc-a").contains("399000").doesNotContain("to-chuc-b");
		assertThat(admin.get("/api/v1/platform/payments.csv?month=2001-01").body()).doesNotContain("to-chuc-a");

		Response centers = admin.get("/api/v1/platform/subscriptions.csv?state=ACTIVE");
		assertThat(centers.status()).isEqualTo(200);
		assertThat(centers.body()).contains("to-chuc-a").doesNotContain("to-chuc-b");

		assertThat((String) TestPostgres.scalar("SELECT new_value FROM platform.audit_events WHERE action = 'subscription.exported'"))
				.isEqualTo("rows=1:state=ACTIVE");
		assertThat(((Number) TestPostgres.scalar("SELECT count(*) FROM platform.audit_events WHERE action = 'saas_payment.exported'")).intValue()).isEqualTo(2);

		TestHttpClient owner = loggedIn("chu.a@example.com");
		assertThat(owner.get("/api/v1/platform/payments.csv").status()).isEqualTo(403);
		assertThat(owner.get("/api/v1/platform/subscriptions.csv").status()).isEqualTo(403);
	}

	private Response createPlan(String price) throws Exception {
		return admin.post("/api/v1/platform/plans", planBody(price));
	}

	private static String planBody(String price) {
		return "{\"code\":\"" + NEW_PLAN + "\",\"name\":\"Pilot mo rong\",\"studentLimit\":100,\"monthlyPrice\":" + price + "}";
	}

	private Response record(ProvisionedTenant tenant, String key, String plan, int months, String amount) throws Exception {
		return admin.postWithHeader("/api/v1/platform/tenants/" + tenant.id() + "/payments",
				"{\"planCode\":\"" + plan + "\",\"months\":" + months + ",\"amount\":" + amount + ",\"method\":\"CASH\"}", "Idempotency-Key", key);
	}

	private static String preview(ProvisionedTenant tenant, String plan, int months, int discount) {
		return "/api/v1/platform/tenants/" + tenant.id() + "/payments/preview?planCode=" + plan + "&months=" + months + "&discountPercent=" + discount;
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
