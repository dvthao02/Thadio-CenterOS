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

/** Tạo tài khoản, thêm/gỡ chủ trung tâm và quản trị platform từ màn quản trị: mọi việc trao quyền phải xác nhận lại mật khẩu. */
class UserManagementApiIT extends AbstractTenantIT {

	private static final String PASSWORD = "mat-khau-dung-123";
	private static final String CONFIRM = "\"confirmation\":{\"password\":\"" + PASSWORD + "\"}";

	@Value("${local.server.port}")
	private int port;

	@Autowired
	private UserService userService;

	private ProvisionedTenant a;
	private TestHttpClient admin;
	private UUID adminId;

	@BeforeEach
	void setUp() throws Exception {
		TestPostgres.clearIdentity();
		TestPostgres.clearTenants();
		adminId = userService.createUser("admin@example.com", null, "Quản trị", PASSWORD).getId();
		RbacFixtures.grantPlatformAdmin(adminId);
		a = provisionTenant("to-chuc-a", "chu.a@example.com");
		admin = loggedIn("admin@example.com");
	}

	@Test
	@DisplayName("Tạo tài khoản mới trả link một lần; trùng email 409; người thường bị chặn")
	void shouldCreateAccount() throws Exception {
		Response created = admin.post("/api/v1/platform/users", "{\"identifier\":\"Moi@Example.com\",\"displayName\":\"Người mới\"}");

		assertThat(created.status()).isEqualTo(201);
		assertThat(created.<String>json("$.account.email")).isEqualTo("moi@example.com");
		assertThat(created.<String>json("$.passwordLink.token")).hasSizeGreaterThan(30);
		assertThat(created.headers().firstValue("cache-control")).hasValueSatisfying(value -> assertThat(value).contains("no-store"));
		assertThat(admin.post("/api/v1/platform/users", "{\"identifier\":\"moi@example.com\",\"displayName\":\"Trùng\"}").status()).isEqualTo(409);
		assertThat(admin.post("/api/v1/platform/users", "{\"identifier\":\"khong-hop-le\",\"displayName\":\"x\"}").status()).isEqualTo(400);
		assertThat(loggedIn("chu.a@example.com").post("/api/v1/platform/users", "{\"identifier\":\"x@example.com\",\"displayName\":\"x\"}").status())
				.isEqualTo(403);
	}

	@Test
	@DisplayName("Thêm chủ phải đúng mật khẩu; quản trị không làm chủ được; gỡ chủ nhưng không bao giờ gỡ chủ cuối")
	void shouldManageOwners() throws Exception {
		String url = "/api/v1/platform/tenants/" + a.id() + "/owners";
		String body = "{\"identifier\":\"chu.moi@example.com\",\"displayName\":\"Chủ mới\",";

		Response wrong = admin.post(url, body + "\"confirmation\":{\"password\":\"sai-mat-khau\"}}");
		assertThat(wrong.status()).isEqualTo(400);
		assertThat(count("SELECT count(*) FROM platform.users WHERE email = 'chu.moi@example.com'")).isZero();
		assertThat(((Number) TestPostgres.scalar("SELECT failed_attempts FROM platform.credentials WHERE user_id = ?", adminId)).intValue())
				.as("lần nhập sai được đếm").isEqualTo(1);

		Response added = admin.post(url, body + CONFIRM + "}");
		assertThat(added.status()).isEqualTo(201);
		assertThat(added.<List<String>>json("$.tenant.owners[*].displayName")).hasSize(2).contains("Chủ mới");
		assertThat(added.<String>json("$.passwordLink.token")).isNotBlank();
		assertThat(admin.post(url, "{\"identifier\":\"chu.moi@example.com\"," + CONFIRM + "}").status()).isEqualTo(409);
		assertThat(admin.post(url, "{\"identifier\":\"admin@example.com\"," + CONFIRM + "}").status()).isEqualTo(409);

		UUID firstOwner = (UUID) TestPostgres.scalar("SELECT id FROM platform.users WHERE email = 'chu.a@example.com'");
		UUID newOwner = (UUID) TestPostgres.scalar("SELECT id FROM platform.users WHERE email = 'chu.moi@example.com'");
		Response removed = admin.post(url + "/" + firstOwner + "/remove", "{" + CONFIRM + "}");
		assertThat(removed.status()).isEqualTo(200);
		assertThat(removed.<List<String>>json("$.owners[*].displayName")).containsExactly("Chủ mới");
		assertThat(admin.post(url + "/" + newOwner + "/remove", "{" + CONFIRM + "}").status()).isEqualTo(409);
		assertThat(admin.post(url + "/" + newOwner + "/remove", "{}").status()).isEqualTo(400);
	}

	@Test
	@DisplayName("Thêm quản trị bằng tài khoản riêng; không gỡ được chính mình; gỡ thì người đó mất quyền ngay")
	void shouldManagePlatformAdmins() throws Exception {
		String url = "/api/v1/platform/admins";

		assertThat(admin.post(url, "{\"identifier\":\"chu.a@example.com\"," + CONFIRM + "}").status()).as("đang thuộc trung tâm").isEqualTo(409);
		Response added = admin.post(url, "{\"identifier\":\"admin2@example.com\",\"displayName\":\"Quản trị hai\"," + CONFIRM + "}");
		assertThat(added.status()).isEqualTo(201);
		assertThat(added.<Boolean>json("$.account.hasPlatformRole")).isTrue();
		assertThat(added.<String>json("$.passwordLink.token")).isNotBlank();
		String second = added.json("$.account.id");
		assertThat(admin.post(url, "{\"identifier\":\"admin2@example.com\"," + CONFIRM + "}").status()).isEqualTo(409);
		assertThat(admin.post("/api/v1/platform/users/" + second + "/password-link", "").status()).as("sau đó không cấp link được").isEqualTo(409);

		assertThat(admin.post(url + "/" + adminId + "/remove", "{" + CONFIRM + "}").status()).isEqualTo(409);
		Response removed = admin.post(url + "/" + second + "/remove", "{" + CONFIRM + "}");
		assertThat(removed.status()).isEqualTo(200);
		assertThat(removed.<Boolean>json("$.hasPlatformRole")).isFalse();
		assertThat(count("SELECT count(*) FROM platform.audit_events WHERE action IN ('platform_admin.granted', 'platform_admin.revoked')"))
				.isEqualTo(2);
	}

	private static long count(String sql) throws Exception {
		return ((Number) TestPostgres.scalar(sql)).longValue();
	}

	private TestHttpClient loggedIn(String email) throws Exception {
		TestHttpClient client = new TestHttpClient(port);
		client.get("/api/v1/auth/csrf");
		assertThat(client.post("/api/v1/auth/login", "{\"identifier\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}").status())
				.isEqualTo(200);
		return client;
	}

}
