package com.classos.platform;

import static org.assertj.core.api.Assertions.assertThat;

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

/** Đăng ký dùng thử: người ngoài chỉ gửi được; duyệt mới tạo trung tâm, và chỉ một lần. */
class RegistrationRequestApiIT extends AbstractTenantIT {

	private static final String PASSWORD = "mat-khau-dung-123";
	private static final String SUBMIT = "/api/v1/auth/registration-requests";
	private static final String ADMIN = "/api/v1/platform/registration-requests";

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
		admin = new TestHttpClient(port);
		admin.get("/api/v1/auth/csrf");
		assertThat(admin.post("/api/v1/auth/login", "{\"identifier\":\"admin@example.com\",\"password\":\"" + PASSWORD + "\"}").status()).isEqualTo(200);
	}

	@Test
	@DisplayName("Gửi đăng ký không tạo gì; gửi lại cùng số không sinh dòng mới; người ngoài không đọc được danh sách")
	void shouldAcceptPublicRequestsOnly() throws Exception {
		TestHttpClient guest = guest();
		assertThat(guest.post(SUBMIT, body("Lớp Cô Mai", "0901234567")).status()).isEqualTo(204);
		assertThat(guest.post(SUBMIT, body("Lớp Cô Mai", "+84 901 234 567")).status()).isEqualTo(204);
		assertThat(guest.post(SUBMIT, body("Lớp khác", "123")).status()).isEqualTo(400);
		assertThat(guest.post(SUBMIT, "{\"centerName\":\"\",\"contactName\":\"A\",\"phone\":\"0901234568\"}").status()).isEqualTo(400);
		assertThat(guest.get(ADMIN).status()).isEqualTo(401);

		Response list = admin.get(ADMIN);
		assertThat(list.status()).as(list.body()).isEqualTo(200);
		assertThat(list.<Integer>json("$.totalItems")).isEqualTo(1);
		assertThat(list.<String>json("$.items[0].phone")).isEqualTo("+84901234567");
		assertThat(((Number) TestPostgres.scalar("SELECT count(*) FROM platform.tenants")).intValue()).isZero();
	}

	@Test
	@DisplayName("Duyệt tạo trung tâm kèm liên hệ, đúng một lần; slug trùng thì đăng ký vẫn chờ; từ chối có lý do; audit không chép liên hệ")
	void shouldDecideOnce() throws Exception {
		TestHttpClient guest = guest();
		assertThat(guest.post(SUBMIT, body("Lớp Cô Mai", "0901234567")).status()).isEqualTo(204);
		assertThat(guest.post(SUBMIT, body("Lớp Thầy Nam", "0907654321")).status()).isEqualTo(204);
		List<String> ids = admin.get(ADMIN).json("$.items[*].id");
		provisionTenant("da-co", "chu.cu@example.com");

		String approve = ADMIN + "/" + ids.get(0) + "/approve";
		assertThat(admin.post(approve, tenant("da-co")).status()).isEqualTo(409);
		assertThat(admin.get(ADMIN).<Integer>json("$.totalItems")).isEqualTo(2);

		Response created = admin.post(approve, tenant("lop-co-mai"));
		assertThat(created.status()).as(created.body()).isEqualTo(201);
		String tenantId = created.json("$.id");
		assertThat((String) TestPostgres.scalar("SELECT contact_phone FROM platform.tenants WHERE slug = 'lop-co-mai'")).isEqualTo("+84901234567");
		assertThat(admin.post(approve, tenant("lop-co-mai-2")).status()).isEqualTo(409);
		assertThat(((Number) TestPostgres.scalar("SELECT count(*) FROM platform.tenants")).intValue()).isEqualTo(2);
		assertThat(admin.get(ADMIN + "?status=APPROVED").<String>json("$.items[0].tenantId")).isEqualTo(tenantId);

		String reject = ADMIN + "/" + ids.get(1) + "/reject";
		assertThat(admin.post(reject, "{}").status()).isEqualTo(400);
		assertThat(admin.post(reject, "{\"reason\":\"UNREACHABLE\"}").status()).isEqualTo(204);
		assertThat(admin.post(reject, "{\"reason\":\"SPAM\"}").status()).isEqualTo(409);
		assertThat(admin.post(ADMIN + "/" + UUID.randomUUID() + "/reject", "{\"reason\":\"SPAM\"}").status()).isEqualTo(404);
		assertThat(admin.get(ADMIN).<Integer>json("$.totalItems")).isZero();
		assertThat(((Number) TestPostgres.scalar("SELECT count(*) FROM platform.audit_events WHERE action LIKE 'registration.%'")).intValue()).isEqualTo(2);
		assertThat(((Number) TestPostgres.scalar("SELECT count(*) FROM platform.audit_events WHERE new_value LIKE '%0901%' OR new_value LIKE '%+84%'")).intValue()).isZero();
	}

	@Test
	@DisplayName("Số đã có tài khoản: người duyệt được báo trước, và duyệt không tự gắn tài khoản đó khi chưa xác nhận")
	void shouldNotSilentlyReuseAccount() throws Exception {
		userService.createUser(null, "0901234567", "Người khác", PASSWORD);
		assertThat(guest().post(SUBMIT, body("Lớp Cô Mai", "0901234567")).status()).isEqualTo(204);
		Response list = admin.get(ADMIN);
		assertThat(list.<String>json("$.items[0].existingAccountName")).isEqualTo("Người khác");

		String approve = ADMIN + "/" + list.<String>json("$.items[0].id") + "/approve";
		Response refused = admin.post(approve, tenant("lop-co-mai"));
		assertThat(refused.status()).isEqualTo(409);
		assertThat(refused.<String>json("$.code")).isEqualTo("ACCOUNT_EXISTS");
		assertThat(((Number) TestPostgres.scalar("SELECT count(*) FROM platform.tenants")).intValue()).isZero();
		assertThat(admin.get(ADMIN).<Integer>json("$.totalItems")).isEqualTo(1);

		assertThat(admin.post(approve, tenant("lop-co-mai").replace("}", ",\"useExistingAccount\":true}")).status()).isEqualTo(201);
	}

	private TestHttpClient guest() throws Exception {
		TestHttpClient client = new TestHttpClient(port);
		client.get("/api/v1/auth/csrf");
		return client;
	}

	private static String body(String centerName, String phone) {
		return "{\"centerName\":\"" + centerName + "\",\"contactName\":\"Người liên hệ\",\"phone\":\"" + phone + "\"}";
	}

	private static String tenant(String slug) {
		return "{\"slug\":\"" + slug + "\",\"name\":\"Lớp Cô Mai\",\"ownerIdentifier\":\"0901234567\",\"ownerDisplayName\":\"Cô Mai\"}";
	}

}
