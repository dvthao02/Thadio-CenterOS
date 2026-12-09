package com.classos.platform;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.SQLException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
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

/** Chăm hạn và doanh thu: tài khoản nhận phí, tin nhắc phí kèm VietQR, doanh thu theo tháng và gói. */
class BillingCareApiIT extends AbstractTenantIT {

	private static final String PASSWORD = "mat-khau-dung-123";

	@Value("${local.server.port}")
	private int port;

	@Autowired
	private UserService userService;

	private ProvisionedTenant a;
	private TestHttpClient admin;

	@BeforeEach
	void setUp() throws Exception {
		TestPostgres.clearIdentity();
		TestPostgres.clearTenants();
		resetBankAccount();
		UUID adminId = userService.createUser("admin@example.com", null, "Quản trị", PASSWORD).getId();
		RbacFixtures.grantPlatformAdmin(adminId);
		a = provisionTenant("to-chuc-a", "chu.a@example.com");
		admin = loggedIn("admin@example.com");
	}

	/** Dòng cài đặt dùng chung cho mọi test: trả về chưa khai tài khoản và version 0 (test khác dựa vào version). */
	@AfterEach
	void resetBankAccount() throws SQLException {
		TestPostgres.execute("UPDATE platform.billing_settings SET bank_bin = NULL, bank_name = NULL, bank_account = NULL, bank_account_name = NULL, version = 0");
	}

	@Test
	@DisplayName("Chưa khai tài khoản thì tin nhắc không có QR; khai rồi thì có QR và nội dung chuyển khoản; không tạo khoản thu nào")
	void shouldComposeFeeReminder() throws Exception {
		String url = "/api/v1/platform/tenants/" + a.id() + "/fee-reminder?months=3";
		Response plain = admin.get(url);
		assertThat(plain.status()).isEqualTo(200);
		assertThat(plain.<String>json("$.planCode")).isEqualTo("CENTER");
		assertThat(plain.<Object>json("$.qrSvg")).isNull();
		assertThat(plain.<String>json("$.message")).contains("Tổ chức to-chuc-a", "dùng thử", "3 tháng").doesNotContain("Chuyển khoản");

		int version = admin.get("/api/v1/platform/settings").json("$.version");
		Response saved = admin.put("/api/v1/platform/settings/bank-account",
				"{\"bankBin\":\"970436\",\"bankName\":\"Vietcombank\",\"accountNumber\":\"0123456789\",\"accountName\":\"CONG TY THU\",\"version\":" + version + "}");
		assertThat(saved.status()).isEqualTo(200);
		assertThat(saved.<String>json("$.bankAccount")).isEqualTo("0123456789");
		assertThat(admin.put("/api/v1/platform/settings/bank-account",
				"{\"bankBin\":\"970436\",\"accountNumber\":\"0123456789\",\"accountName\":\"x\",\"version\":" + version + "}").status()).isEqualTo(409);
		assertThat(admin.put("/api/v1/platform/settings/bank-account",
				"{\"bankBin\":\"97\",\"accountNumber\":\"1\",\"accountName\":\"x\",\"version\":" + (version + 1) + "}").status()).isEqualTo(400);
		assertThat((String) TestPostgres.scalar("SELECT new_value FROM platform.audit_events WHERE action = 'billing_settings.updated'"))
				.isEqualTo("bank=970436:****6789");

		Response withQr = admin.get(url);
		assertThat(withQr.<String>json("$.qrSvg")).contains("<svg");
		assertThat(withQr.<String>json("$.message")).contains("Vietcombank", "0123456789", "CLASSOS to chuc a");

		assertThat(admin.get(url.replace("months=3", "months=0")).status()).isEqualTo(400);
		assertThat(admin.get(url + "&planCode=FREE").status()).isEqualTo(400);
		assertThat(admin.get("/api/v1/platform/tenants/" + UUID.randomUUID() + "/fee-reminder").status()).isEqualTo(404);
		assertThat(loggedIn("chu.a@example.com").get(url).status()).isEqualTo(403);
		assertThat(((Number) TestPostgres.scalar("SELECT count(*) FROM platform.saas_payments")).intValue()).isZero();
		assertThat(admin.get("/api/v1/platform/subscriptions").<List<String>>json("$.items[*].planCode")).containsExactly("CENTER");
	}

	@Test
	@DisplayName("Đợt thu gia hạn: dự kiến thu theo số tháng, đánh dấu đã nhắc theo kỳ hạn, gia hạn xong thì ra khỏi danh sách")
	void shouldRunRenewalRound() throws Exception {
		LocalDate today = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));
		String url = "/api/v1/platform/renewals?months=3";
		String sent = "/api/v1/platform/tenants/" + a.id() + "/fee-reminder/sent";
		TestPostgres.execute("UPDATE platform.subscriptions SET started_on = DATE '2020-01-01', ends_on = DATE '" + today.plusDays(90) + "'");
		assertThat(admin.get(url).<List<Object>>json("$.items")).isEmpty();
		assertThat(admin.post(sent, "{}").status()).isEqualTo(409);

		TestPostgres.execute("UPDATE platform.subscriptions SET ends_on = DATE '" + today.minusDays(2) + "'");
		Response before = admin.get(url);
		assertThat(before.status()).as(before.body()).isEqualTo(200);
		assertThat(before.<String>json("$.items[0].state")).isEqualTo("EXPIRED");
		assertThat(before.<Integer>json("$.items[0].daysLeft")).isEqualTo(-2);
		assertThat(before.<String>json("$.items[0].amount")).isEqualTo("1197000");
		assertThat(before.<String>json("$.totalAmount")).isEqualTo("1197000");
		assertThat(before.<Object>json("$.items[0].lastRemindedAt")).isNull();

		assertThat(admin.post(sent, "{}").status()).isEqualTo(204);
		Response after = admin.get(url);
		assertThat(after.<Object>json("$.items[0].lastRemindedAt")).isNotNull();
		assertThat(after.<String>json("$.items[0].lastRemindedByName")).isEqualTo("Quản trị");
		assertThat(((Number) TestPostgres.scalar("SELECT count(*) FROM platform.audit_events WHERE action = 'renewal.reminded'")).intValue()).isEqualTo(1);

		// Kỳ hạn mới: dấu đã nhắc của kỳ cũ không còn tính.
		TestPostgres.execute("UPDATE platform.subscriptions SET ends_on = DATE '" + today.plusDays(3) + "'");
		assertThat(admin.get(url).<Object>json("$.items[0].lastRemindedAt")).isNull();

		pay("CENTER", 3, 1197000, today, "khoan-thu-0003");
		assertThat(admin.get(url).<List<Object>>json("$.items")).isEmpty();

		assertThat(admin.get("/api/v1/platform/renewals?months=0").status()).isEqualTo(400);
		TestHttpClient owner = loggedIn("chu.a@example.com");
		assertThat(owner.get(url).status()).isEqualTo(403);
		assertThat(owner.post(sent, "{}").status()).isEqualTo(403);
	}

	@Test
	@DisplayName("Doanh thu theo tháng có đủ tháng trống, theo gói, bỏ khoản đã hủy")
	void shouldReportRevenue() throws Exception {
		LocalDate today = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));
		pay("CENTER", 1, 399000, today, "khoan-thu-0001");
		String voided = pay("CENTER", 1, 399000, today, "khoan-thu-0002");
		assertThat(admin.post("/api/v1/platform/payments/" + voided + "/void", "{\"reason\":\"DUPLICATE\"}").status()).isEqualTo(200);

		Response report = admin.get("/api/v1/platform/revenue?months=3");

		assertThat(report.status()).isEqualTo(200);
		assertThat(report.<String>json("$.totalAmount")).isEqualTo("399000");
		assertThat(report.<Integer>json("$.payments")).isEqualTo(1);
		assertThat(report.<List<String>>json("$.months[*].amount")).containsExactly("0", "0", "399000");
		assertThat(report.<String>json("$.months[2].month")).isEqualTo(today.toString().substring(0, 7));
		assertThat(report.<List<String>>json("$.plans[*].planCode")).containsExactly("CENTER");
		assertThat(admin.get("/api/v1/platform/revenue?months=100").status()).isEqualTo(400);
		assertThat(loggedIn("chu.a@example.com").get("/api/v1/platform/revenue").status()).isEqualTo(403);
	}

	private String pay(String plan, int months, int amount, LocalDate on, String key) throws Exception {
		Response response = admin.postWithHeader("/api/v1/platform/tenants/" + a.id() + "/payments",
				"{\"planCode\":\"" + plan + "\",\"months\":" + months + ",\"amount\":" + amount + ",\"method\":\"CASH\",\"receivedOn\":\"" + on + "\"}",
				"Idempotency-Key", key);
		assertThat(response.status()).as(response.body()).isEqualTo(201);
		return response.json("$.id");
	}

	private TestHttpClient loggedIn(String email) throws Exception {
		TestHttpClient client = new TestHttpClient(port);
		client.get("/api/v1/auth/csrf");
		assertThat(client.post("/api/v1/auth/login", "{\"identifier\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}").status())
				.isEqualTo(200);
		return client;
	}

}
