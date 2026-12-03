package com.classos.tenancy;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.SQLException;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;

import com.classos.platform.identity.UserService;
import com.classos.support.AbstractTenantIT;
import com.classos.support.RbacFixtures;
import com.classos.support.TestHttpClient;
import com.classos.support.TestHttpClient.Response;
import com.classos.support.TestPostgres;

/** Tenant context qua HTTP thật: đã kiểm quyền thì đọc đúng schema; sai tenant, tạm khóa, endpoint platform thì đóng cửa. */
class TenantHttpContextIT extends AbstractTenantIT {

	private static final String PASSWORD = "mat-khau-dung-123";

	@Value("${local.server.port}")
	private int port;

	@Autowired
	private UserService userService;

	private ProvisionedTenant a;
	private ProvisionedTenant b;

	@BeforeEach
	void setUp() throws SQLException {
		TestPostgres.clearIdentity();
		TestPostgres.clearTenants();
		a = provisionTenant("to-chuc-a", "chu.a@example.com");
		b = provisionTenant("to-chuc-b", "chu.b@example.com");
		insertBranch(a, SAME_ID, "Cơ sở của A");
		insertBranch(b, SAME_ID, "Cơ sở của B");
	}

	@Test
	@DisplayName("Chủ A đọc đúng dữ liệu của A (không có gì của B); chủ B đọc đúng dữ liệu của B; search_path đúng schema")
	void shouldServeEachTenantItsOwnData() throws Exception {
		Response forA = loggedIn("chu.a@example.com").get(path(a));
		Response forB = loggedIn("chu.b@example.com").get(path(b));

		assertThat(forA.status()).isEqualTo(200);
		assertThat(forA.<List<String>>json("$.branches")).containsExactly("Chi nhánh chính", "Cơ sở của A");
		assertThat(forA.<String>json("$.snapshot.searchPath")).isEqualTo("pg_catalog, " + a.schema());
		assertThat(forA.<String>json("$.snapshot.currentUser")).isEqualTo("classos_tenant");
		assertThat(forB.<List<String>>json("$.branches")).containsExactly("Chi nhánh chính", "Cơ sở của B");
		assertThat(forB.<String>json("$.snapshot.searchPath")).isEqualTo("pg_catalog, " + b.schema());
	}

	@Test
	@DisplayName("Chủ A gọi bằng tenantId của B (biết cả UUID dữ liệu): 404, không đọc được gì")
	void shouldNotLetTenantAReadTenantB() throws Exception {
		Response response = loggedIn("chu.a@example.com").get(path(b));

		assertThat(response.status()).isEqualTo(404);
		assertThat(response.body()).doesNotContain("Cơ sở của B");
	}

	@Test
	@DisplayName("Header/tham số giả (X-Tenant-Id, schema, tenantId) không có tác dụng: vẫn đọc đúng tenant của đường dẫn đã kiểm quyền")
	void shouldIgnoreSpoofedTenantHintsFromClient() throws Exception {
		Response response = loggedIn("chu.a@example.com").getWithHeaders(
				path(a) + "?schema=" + b.schema() + "&tenantId=" + b.id() + "&search_path=" + b.schema(),
				"X-Tenant-Id", b.id().toString(), "X-Schema", b.schema());

		assertThat(response.status()).isEqualTo(200);
		assertThat(response.<List<String>>json("$.branches")).containsExactly("Chi nhánh chính", "Cơ sở của A");
		assertThat(response.<String>json("$.snapshot.searchPath")).isEqualTo("pg_catalog, " + a.schema());
	}

	@Test
	@DisplayName("Chưa đăng nhập: 401. Tenant bị tạm khóa: 403 TENANT_UNAVAILABLE; mở lại thì đọc được")
	void shouldRejectAnonymousAndSuspended() throws Exception {
		TestHttpClient anonymous = new TestHttpClient(port);
		TestHttpClient owner = loggedIn("chu.a@example.com");
		assertThat(owner.get(path(a)).status()).isEqualTo(200);

		TestPostgres.execute("UPDATE platform.tenants SET status = 'SUSPENDED' WHERE id = ?", a.id());
		Response suspended = owner.get(path(a));
		TestPostgres.execute("UPDATE platform.tenants SET status = 'ACTIVE' WHERE id = ?", a.id());

		assertThat(anonymous.get(path(a)).status()).isEqualTo(401);
		assertThat(suspended.status()).isEqualTo(403);
		assertThat(suspended.<String>json("$.code")).isEqualTo("TENANT_UNAVAILABLE");
		assertThat(owner.get(path(a)).status()).isEqualTo(200);
	}

	@Test
	@DisplayName("Endpoint platform cố truy cập dữ liệu tenant: đóng cửa (500 chung chung), không lộ dữ liệu hay tên schema")
	void shouldFailClosedWhenPlatformEndpointTouchesTenantData() throws Exception {
		UUID admin = userService.createUser("admin@example.com", null, "Quản trị", PASSWORD).getId();
		RbacFixtures.grantPlatformAdmin(admin);

		Response response = loggedIn("admin@example.com").get("/api/v1/platform/probe/tenant-data");

		assertThat(response.status()).isEqualTo(500);
		assertThat(response.<String>json("$.code")).isEqualTo("INTERNAL_ERROR");
		assertThat(response.body()).doesNotContain("Chi nhánh").doesNotContain(a.schema()).doesNotContain(b.schema());
	}

	private TestHttpClient loggedIn(String email) throws Exception {
		TestHttpClient client = new TestHttpClient(port);
		client.get("/api/v1/auth/csrf");
		Response login = client.post("/api/v1/auth/login",
				"{\"identifier\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}");
		assertThat(login.status()).isEqualTo(200);
		return client;
	}

	private static String path(ProvisionedTenant tenant) {
		return "/api/v1/tenants/" + tenant.id() + "/probe/branches";
	}

}
