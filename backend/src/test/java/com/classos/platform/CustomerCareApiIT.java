package com.classos.platform;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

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

/** Chăm sóc khách: ghi chú, lịch hẹn đến hạn và mức dùng (chỉ con số, không mở dữ liệu của trung tâm). */
class CustomerCareApiIT extends AbstractTenantIT {

	private static final String PASSWORD = "mat-khau-dung-123";
	private static final LocalDate TODAY = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));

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
		UUID adminId = userService.createUser("admin@example.com", null, "Quản trị", PASSWORD).getId();
		RbacFixtures.grantPlatformAdmin(adminId);
		a = provisionTenant("to-chuc-a", "chu.a@example.com");
		admin = loggedIn("admin@example.com");
	}

	@Test
	@DisplayName("Lịch hẹn đến ngày hiện trong việc cần làm cho tới khi đánh dấu xong; audit không chép nội dung")
	void shouldTrackFollowUps() throws Exception {
		String url = "/api/v1/platform/tenants/" + a.id() + "/care-notes";
		Response dueNow = admin.post(url, "{\"body\":\"Gọi hỏi thăm\",\"followUpOn\":\"" + TODAY + "\"}");
		assertThat(dueNow.status()).as(dueNow.body()).isEqualTo(201);
		assertThat(admin.post(url, "{\"body\":\"Hẹn tuần sau\",\"followUpOn\":\"" + TODAY.plusDays(7) + "\"}").status()).isEqualTo(201);
		Response plain = admin.post(url, "{\"body\":\"Chỉ ghi nhớ\"}");
		assertThat(plain.status()).isEqualTo(201);

		assertThat(admin.get(url).<List<String>>json("$[*].body")).containsExactly("Chỉ ghi nhớ", "Hẹn tuần sau", "Gọi hỏi thăm");
		Response due = admin.get("/api/v1/platform/care-notes/due");
		assertThat(due.<Integer>json("$.total")).isEqualTo(1);
		assertThat(due.<String>json("$.items[0].body")).isEqualTo("Gọi hỏi thăm");

		String done = "/api/v1/platform/care-notes/" + dueNow.<String>json("$.id") + "/done";
		assertThat(admin.post(done, "{}").<Object>json("$.doneAt")).isNotNull();
		assertThat(admin.post(done, "{}").status()).isEqualTo(409);
		assertThat(admin.post("/api/v1/platform/care-notes/" + plain.<String>json("$.id") + "/done", "{}").status()).isEqualTo(409);
		assertThat(admin.post("/api/v1/platform/care-notes/" + UUID.randomUUID() + "/done", "{}").status()).isEqualTo(404);
		assertThat(admin.get("/api/v1/platform/care-notes/due").<Integer>json("$.total")).isZero();
		assertThat(((Number) TestPostgres.scalar("SELECT count(*) FROM platform.audit_events WHERE action LIKE 'care_note.%'")).intValue()).isEqualTo(4);
		assertThat(((Number) TestPostgres.scalar("SELECT count(*) FROM platform.audit_events WHERE new_value LIKE '%Gọi%' OR new_value LIKE '%ghi nhớ%'")).intValue()).isZero();
	}

	@Test
	@DisplayName("Dữ liệu sai bị từ chối; chủ trung tâm và người chưa đăng nhập không vào được")
	void shouldGuard() throws Exception {
		String url = "/api/v1/platform/tenants/" + a.id() + "/care-notes";
		assertThat(admin.post(url, "{\"body\":\" \"}").status()).isEqualTo(400);
		assertThat(admin.post(url, "{\"body\":\"x\",\"followUpOn\":\"" + TODAY.minusDays(1) + "\"}").status()).isEqualTo(400);
		assertThat(admin.get("/api/v1/platform/tenants/" + UUID.randomUUID() + "/care-notes").status()).isEqualTo(404);
		TestHttpClient owner = loggedIn("chu.a@example.com");
		assertThat(owner.get(url).status()).isEqualTo(403);
		assertThat(owner.get("/api/v1/platform/tenants/" + a.id() + "/usage").status()).isEqualTo(403);
		assertThat(owner.get("/api/v1/platform/care-notes/due").status()).isEqualTo(403);
		assertThat(new TestHttpClient(port).get(url).status()).isEqualTo(401);
	}

	@Test
	@DisplayName("Mức dùng trả con số học viên và lần đăng nhập gần nhất; quản trị vẫn không đọc được hồ sơ học viên")
	void shouldReportUsageWithoutExposingRecords() throws Exception {
		String students = "/api/v1/tenants/" + a.id() + "/students";
		String url = "/api/v1/platform/tenants/" + a.id() + "/usage";
		assertThat(admin.get(url).<Object>json("$.lastSignInAt")).isNull();

		TestHttpClient owner = loggedIn("chu.a@example.com");
		assertThat(owner.post(students, "{\"fullName\":\"Học viên 1\"}").status()).isEqualTo(201);
		assertThat(owner.post(students, "{\"fullName\":\"Học viên 2\"}").status()).isEqualTo(201);

		Response usage = admin.get(url);
		assertThat(usage.status()).as(usage.body()).isEqualTo(200);
		assertThat(usage.<Integer>json("$.activeStudents")).isEqualTo(2);
		assertThat(usage.<Integer>json("$.activeMembers")).isEqualTo(1);
		assertThat(usage.<Object>json("$.lastSignInAt")).isNotNull();
		assertThat(usage.body()).doesNotContain("Học viên");
		assertThat(admin.get(students).status()).isIn(403, 404);

		assertThat(admin.post("/api/v1/platform/tenants/" + a.id() + "/suspend", "{\"reason\":\"OTHER\"}").status()).isEqualTo(200);
		assertThat(admin.get(url).<Object>json("$.activeStudents")).isNull();
	}

	@Test
	@DisplayName("Sức khỏe khách hàng xếp tình trạng từ con số; không lộ hồ sơ, không tính trung tâm đã khóa")
	void shouldRankCustomers() throws Exception {
		ProvisionedTenant b = provisionTenant("to-chuc-b", "chu.b@example.com");
		String url = "/api/v1/platform/customer-health";
		TestHttpClient owner = loggedIn("chu.a@example.com");
		assertThat(owner.post("/api/v1/tenants/" + a.id() + "/students", "{\"fullName\":\"Học viên 1\"}").status()).isEqualTo(201);

		Response health = admin.get(url);
		assertThat(health.status()).as(health.body()).isEqualTo(200);
		assertThat(health.<List<String>>json("$.items[*].stage")).containsExactly("NOT_SIGNED_IN", "NO_DATA");
		assertThat(health.<List<String>>json("$.items[*].tenantId")).containsExactly(b.id().toString(), a.id().toString());
		assertThat(health.<Integer>json("$.items[1].activeStudents")).isEqualTo(1);
		assertThat(health.<Integer>json("$.items[1].issuedInvoices")).isZero();
		assertThat(health.<Boolean>json("$.isTruncated")).isFalse();
		assertThat(health.body()).doesNotContain("Học viên");

		assertThat(admin.post("/api/v1/platform/tenants/" + b.id() + "/suspend", "{\"reason\":\"OTHER\"}").status()).isEqualTo(200);
		assertThat(admin.get(url).<List<String>>json("$.items[*].tenantId")).containsExactly(a.id().toString());
		assertThat(owner.get(url).status()).isEqualTo(403);
		assertThat(new TestHttpClient(port).get(url).status()).isEqualTo(401);
	}

	private TestHttpClient loggedIn(String email) throws Exception {
		TestHttpClient client = new TestHttpClient(port);
		client.get("/api/v1/auth/csrf");
		assertThat(client.post("/api/v1/auth/login", "{\"identifier\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}").status())
				.isEqualTo(200);
		return client;
	}

}
