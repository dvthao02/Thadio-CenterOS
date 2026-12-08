package com.classos.platform;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.ZoneId;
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
import com.classos.support.AbstractTenantIT;
import com.classos.support.RbacFixtures;
import com.classos.support.TestHttpClient;
import com.classos.support.TestHttpClient.Response;
import com.classos.support.TestPostgres;

/** Thông báo gửi trung tâm: đúng người nhận, đúng trung tâm, đúng thời gian; chỉ quản trị platform đăng và gỡ. */
class AnnouncementApiIT extends AbstractTenantIT {

	private static final String PASSWORD = "mat-khau-dung-123";
	private static final LocalDate TODAY = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));
	private static final String ADMIN_PATH = "/api/v1/platform/announcements";

	@Value("${local.server.port}")
	private int port;

	@Autowired
	private UserService userService;

	@Autowired
	private MembershipService memberships;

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
		member(a, "giao.vien@example.com", TenantRole.TEACHER);
		member(a, "phu.huynh@example.com", TenantRole.GUARDIAN);
		admin = loggedIn("admin@example.com");
	}

	@Test
	@DisplayName("Chủ thấy cả hai, giáo viên chỉ thấy thông báo cho mọi nhân sự, phụ huynh và trung tâm khác không đọc được")
	void shouldReachOnlyIntendedReaders() throws Exception {
		assertThat(publish(null, "STAFF", "INFO", "Bao tri toi nay", TODAY, TODAY).status()).isEqualTo(201);
		assertThat(publish(a.id(), "MANAGERS", "WARNING", "Sap het han goi", TODAY, TODAY.plusDays(7)).status()).isEqualTo(201);
		assertThat(publish(null, "STAFF", "INFO", "Chua toi ngay", TODAY.plusDays(3), TODAY.plusDays(5)).<String>json("$.state")).isEqualTo("SCHEDULED");

		Response owner = loggedIn("chu.a@example.com").get(notices(a));
		assertThat(owner.status()).isEqualTo(200);
		// Cảnh báo đứng trước; thông báo chưa đến ngày không hiện.
		assertThat(owner.<List<String>>json("$[*].title")).containsExactly("Sap het han goi", "Bao tri toi nay");
		assertThat(owner.body()).doesNotContain("createdByName").doesNotContain("audience");

		TestHttpClient teacher = loggedIn("giao.vien@example.com");
		assertThat(teacher.get(notices(a)).<List<String>>json("$[*].title")).containsExactly("Bao tri toi nay");
		// Không phải thành viên: trả 404 như mọi dữ liệu của trung tâm khác, không xác nhận trung tâm có tồn tại.
		assertThat(teacher.get(notices(b)).status()).isEqualTo(404);
		assertThat(loggedIn("phu.huynh@example.com").get(notices(a)).status()).isEqualTo(403);
		assertThat(loggedIn("chu.b@example.com").get(notices(b)).<List<String>>json("$[*].title")).containsExactly("Bao tri toi nay");
	}

	@Test
	@DisplayName("Gỡ thì hết hiện, gỡ lần hai 409; nhật ký có phạm vi và ngày, không chép nội dung")
	void shouldStopAndAudit() throws Exception {
		String id = publish(a.id(), "STAFF", "INFO", "Tieu de rieng tu", TODAY, TODAY).json("$.id");
		assertThat(admin.post(ADMIN_PATH + "/" + id + "/stop", "{}").<String>json("$.state")).isEqualTo("STOPPED");
		assertThat(admin.post(ADMIN_PATH + "/" + id + "/stop", "{}").status()).isEqualTo(409);
		assertThat(loggedIn("chu.a@example.com").get(notices(a)).<List<String>>json("$[*].title")).isEmpty();
		assertThat(admin.get(ADMIN_PATH).<Integer>json("$.totalItems")).isEqualTo(1);

		assertThat((String) TestPostgres.scalar("SELECT new_value FROM platform.audit_events WHERE action = 'announcement.published' AND tenant_id = ?", a.id()))
				.isEqualTo("audience=STAFF:level=INFO:from=" + TODAY + ":to=" + TODAY);
		assertThat(((Number) TestPostgres.scalar("SELECT count(*) FROM platform.audit_events WHERE action = 'announcement.stopped'")).intValue()).isEqualTo(1);
	}

	@Test
	@DisplayName("Ngày sai bị từ chối; người của trung tâm không đăng được thông báo")
	void shouldValidateAndProtect() throws Exception {
		assertThat(publish(null, "STAFF", "INFO", "Qua han", TODAY.minusDays(3), TODAY.minusDays(1)).status()).isEqualTo(400);
		assertThat(publish(null, "STAFF", "INFO", "Nguoc ngay", TODAY.plusDays(5), TODAY.plusDays(1)).status()).isEqualTo(400);
		assertThat(publish(UUID.randomUUID(), "STAFF", "INFO", "La", TODAY, TODAY).status()).isEqualTo(404);
		TestHttpClient owner = loggedIn("chu.a@example.com");
		assertThat(owner.get(ADMIN_PATH).status()).isEqualTo(403);
		assertThat(owner.post(ADMIN_PATH, body(null, "STAFF", "INFO", "Gia mao", TODAY, TODAY)).status()).isEqualTo(403);
	}

	private void member(ProvisionedTenant tenant, String email, TenantRole role) {
		UUID userId = userService.createUser(email, null, "Người " + role, PASSWORD).getId();
		memberships.grant(tenant.id(), userId, Set.of(role));
	}

	private Response publish(UUID tenantId, String audience, String level, String title, LocalDate startsOn, LocalDate endsOn) throws Exception {
		return admin.post(ADMIN_PATH, body(tenantId, audience, level, title, startsOn, endsOn));
	}

	private static String body(UUID tenantId, String audience, String level, String title, LocalDate startsOn, LocalDate endsOn) {
		return "{\"tenantId\":" + (tenantId == null ? "null" : "\"" + tenantId + "\"") + ",\"audience\":\"" + audience + "\",\"level\":\"" + level
				+ "\",\"title\":\"" + title + "\",\"body\":\"Noi dung\",\"startsOn\":\"" + startsOn + "\",\"endsOn\":\"" + endsOn + "\"}";
	}

	private static String notices(ProvisionedTenant tenant) {
		return "/api/v1/tenants/" + tenant.id() + "/announcements";
	}

	private TestHttpClient loggedIn(String identifier) throws Exception {
		TestHttpClient client = new TestHttpClient(port);
		client.get("/api/v1/auth/csrf");
		assertThat(client.post("/api/v1/auth/login", "{\"identifier\":\"" + identifier + "\",\"password\":\"" + PASSWORD + "\"}").status()).isEqualTo(200);
		return client;
	}

}
