package com.classos.platform;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.SQLException;
import java.time.LocalDate;
import java.time.ZoneId;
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

/** Cài đặt gói và dùng thử: áp dụng thật, có audit, chống ghi đè, chỉ quản trị platform. */
class PlanSettingsApiIT extends AbstractTenantIT {

	private static final String PASSWORD = "mat-khau-dung-123";
	private static final LocalDate TODAY = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));

	@Value("${local.server.port}")
	private int port;

	@Autowired
	private UserService userService;

	private TestHttpClient admin;

	@BeforeEach
	void setUp() throws Exception {
		TestPostgres.clearIdentity();
		TestPostgres.clearTenants();
		UUID adminId = userService.createUser("admin@example.com", null, "Quản trị", PASSWORD).getId();
		RbacFixtures.grantPlatformAdmin(adminId);
		admin = loggedIn("admin@example.com");
	}

	/** Gói và cài đặt là dữ liệu dùng chung của mọi test: trả về giá trị gốc. */
	@AfterEach
	void restoreDefaults() throws SQLException {
		TestPostgres.execute("UPDATE platform.plans SET student_limit = 20, monthly_price = 0, version = 0 WHERE code = 'FREE'");
		TestPostgres.execute("UPDATE platform.plans SET student_limit = 60, monthly_price = 99000, version = 0 WHERE code = 'TEACHER'");
		TestPostgres.execute("UPDATE platform.billing_settings SET trial_days = 30, trial_plan_code = 'CENTER', expiring_days = 14, version = 0");
	}

	@Test
	@DisplayName("Sửa giá và hạn mức gói áp dụng ngay cho trung tâm đang dùng; bản cũ bị từ chối 409; có audit cũ→mới")
	void shouldUpdatePlan() throws Exception {
		ProvisionedTenant tenant = provisionTenant("to-chuc-a", "chu.a@example.com");
		assertThat(admin.put("/api/v1/platform/tenants/" + tenant.id() + "/subscription", "{\"planCode\":\"TEACHER\",\"status\":\"ACTIVE\"}").status()).isEqualTo(200);

		Response updated = admin.put("/api/v1/platform/plans/TEACHER", "{\"studentLimit\":1,\"monthlyPrice\":\"120000\",\"version\":0}");
		assertThat(updated.status()).isEqualTo(200);
		assertThat(updated.<String>json("$.monthlyPrice")).isEqualTo("120000");
		assertThat(updated.<Integer>json("$.version")).isEqualTo(1);

		TestHttpClient owner = loggedIn("chu.a@example.com");
		String students = "/api/v1/tenants/" + tenant.id() + "/students";
		assertThat(owner.post(students, "{\"fullName\":\"Học viên 1\"}").status()).isEqualTo(201);
		assertThat(owner.post(students, "{\"fullName\":\"Học viên 2\"}").<String>json("$.code")).isEqualTo("PLAN_LIMIT_REACHED");

		assertThat(admin.put("/api/v1/platform/plans/TEACHER", "{\"studentLimit\":99,\"monthlyPrice\":\"1\",\"version\":0}").status()).isEqualTo(409);
		Response unlimited = admin.put("/api/v1/platform/plans/TEACHER", "{\"studentLimit\":null,\"monthlyPrice\":\"120000\",\"version\":1}");
		assertThat((Object) unlimited.json("$.studentLimit")).isNull();
		assertThat(owner.post(students, "{\"fullName\":\"Học viên 2\"}").status()).isEqualTo(201);
		assertThat(((Number) TestPostgres.scalar("SELECT count(*) FROM platform.audit_events WHERE action = 'plan.updated' AND old_value = 'TEACHER:60:99000' AND new_value = 'TEACHER:1:120000'")).intValue()).isEqualTo(1);
	}

	@Test
	@DisplayName("Dùng thử và mốc sắp hết hạn: trung tâm tạo sau lấy cấu hình mới; Dashboard và danh sách đổi theo")
	void shouldUpdateTrialSettings() throws Exception {
		assertThat(admin.get("/api/v1/platform/settings").<Integer>json("$.trialDays")).isEqualTo(30);

		Response saved = admin.put("/api/v1/platform/settings", "{\"trialDays\":7,\"trialPlanCode\":\"TEACHER\",\"expiringDays\":3,\"version\":0}");
		assertThat(saved.status()).isEqualTo(200);
		assertThat(saved.<Integer>json("$.version")).isEqualTo(1);

		ProvisionedTenant tenant = provisionTenant("to-chuc-moi", "chu.moi@example.com");
		Response view = admin.get("/api/v1/platform/tenants/" + tenant.id() + "/subscription");
		assertThat(view.<String>json("$.subscription.planCode")).isEqualTo("TEACHER");
		assertThat(view.<String>json("$.subscription.endsOn")).isEqualTo(TODAY.plusDays(7).toString());
		assertThat(admin.get("/api/v1/platform/subscriptions?state=EXPIRING").<Integer>json("$.totalItems")).isZero();
		assertThat(admin.get("/api/v1/platform/dashboard").<Integer>json("$.subscriptions.expiringDays")).isEqualTo(3);

		assertThat(admin.put("/api/v1/platform/settings", "{\"trialDays\":7,\"trialPlanCode\":\"TEACHER\",\"expiringDays\":8,\"version\":1}").status()).isEqualTo(200);
		assertThat(admin.get("/api/v1/platform/subscriptions?state=EXPIRING").<Integer>json("$.totalItems")).isEqualTo(1);
		assertThat(admin.put("/api/v1/platform/settings", "{\"trialDays\":9,\"trialPlanCode\":\"TEACHER\",\"expiringDays\":8,\"version\":1}").status()).isEqualTo(409);
		assertThat(((Number) TestPostgres.scalar("SELECT count(*) FROM platform.audit_events WHERE action = 'billing_settings.updated'")).intValue()).isEqualTo(2);
	}

	@Test
	@DisplayName("Chủ trung tâm không đọc, không sửa; dữ liệu sai bị từ chối; gói miễn phí luôn 0 đồng")
	void shouldGuard() throws Exception {
		userService.createUser("thuong@example.com", null, "Người thường", PASSWORD);
		TestHttpClient user = loggedIn("thuong@example.com");
		assertThat(user.get("/api/v1/platform/settings").status()).isEqualTo(403);
		assertThat(user.put("/api/v1/platform/settings", "{\"trialDays\":7,\"trialPlanCode\":\"TEACHER\",\"expiringDays\":3,\"version\":0}").status()).isEqualTo(403);
		assertThat(user.put("/api/v1/platform/plans/TEACHER", "{\"studentLimit\":1,\"monthlyPrice\":\"1\",\"version\":0}").status()).isEqualTo(403);
		assertThat(new TestHttpClient(port).get("/api/v1/platform/settings").status()).isEqualTo(401);

		for (String body : new String[] { "{\"studentLimit\":0,\"monthlyPrice\":\"1\",\"version\":0}", "{\"studentLimit\":1,\"monthlyPrice\":\"-1\",\"version\":0}",
				"{\"studentLimit\":1,\"monthlyPrice\":\"1.5\",\"version\":0}", "{\"studentLimit\":1,\"version\":0}" }) {
			assertThat(admin.put("/api/v1/platform/plans/TEACHER", body).status()).as(body).isEqualTo(400);
		}
		assertThat(admin.put("/api/v1/platform/plans/FREE", "{\"studentLimit\":20,\"monthlyPrice\":\"1000\",\"version\":0}").status()).isEqualTo(400);
		assertThat(admin.put("/api/v1/platform/plans/KHONG_CO", "{\"studentLimit\":1,\"monthlyPrice\":\"1\",\"version\":0}").status()).isEqualTo(404);
		for (String body : new String[] { "{\"trialDays\":0,\"trialPlanCode\":\"TEACHER\",\"expiringDays\":3,\"version\":0}",
				"{\"trialDays\":91,\"trialPlanCode\":\"TEACHER\",\"expiringDays\":3,\"version\":0}",
				"{\"trialDays\":7,\"trialPlanCode\":\"FREE\",\"expiringDays\":3,\"version\":0}",
				"{\"trialDays\":7,\"trialPlanCode\":\"TEACHER\",\"expiringDays\":61,\"version\":0}" }) {
			assertThat(admin.put("/api/v1/platform/settings", body).status()).as(body).isEqualTo(400);
		}
	}

	private TestHttpClient loggedIn(String identifier) throws Exception {
		TestHttpClient client = new TestHttpClient(port);
		client.get("/api/v1/auth/csrf");
		assertThat(client.post("/api/v1/auth/login", "{\"identifier\":\"" + identifier + "\",\"password\":\"" + PASSWORD + "\"}").status()).isEqualTo(200);
		return client;
	}

}
