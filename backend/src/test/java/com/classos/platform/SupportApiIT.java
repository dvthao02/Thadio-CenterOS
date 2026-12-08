package com.classos.platform;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Connection;
import java.sql.SQLException;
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

/** Sổ hỗ trợ nội bộ: ghi, đổi trạng thái, ghi chú chỉ thêm; trung tâm không nhìn thấy; audit không chứa văn bản tự do. */
class SupportApiIT extends AbstractTenantIT {

	private static final String PASSWORD = "mat-khau-dung-123";
	private static final String URL = "/api/v1/platform/support-cases";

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
	@DisplayName("Ghi yêu cầu, thêm ghi chú, chuyển trạng thái; việc chưa xong lên trước; bản cũ 409; audit chỉ có trạng thái")
	void shouldTrackSupportCase() throws Exception {
		Response created = admin.post(URL, "{\"tenantId\":\"" + a.id() + "\",\"title\":\"  Không đăng nhập được  \",\"note\":\"Gọi lúc sáng\"}");
		assertThat(created.status()).isEqualTo(201);
		assertThat(created.<String>json("$.item.title")).isEqualTo("Không đăng nhập được");
		assertThat(created.<String>json("$.item.status")).isEqualTo("OPEN");
		assertThat(created.<List<String>>json("$.notes[*].body")).containsExactly("Gọi lúc sáng");
		String id = created.json("$.item.id");
		String second = admin.post(URL, "{\"tenantId\":\"" + a.id() + "\",\"title\":\"Xin xuất dữ liệu\"}").json("$.item.id");

		Response noted = admin.post(URL + "/" + id + "/notes", "{\"body\":\"Đã cấp lại link\"}");
		assertThat(noted.status()).isEqualTo(201);
		assertThat(noted.<List<String>>json("$.notes[*].body")).containsExactly("Gọi lúc sáng", "Đã cấp lại link");

		Response done = admin.patch(URL + "/" + id, "{\"status\":\"DONE\",\"version\":0}");
		assertThat(done.status()).isEqualTo(200);
		assertThat(done.<Integer>json("$.item.version")).isEqualTo(1);
		assertThat(admin.patch(URL + "/" + id, "{\"status\":\"OPEN\",\"version\":0}").status()).isEqualTo(409);

		assertThat(admin.get(URL).<List<String>>json("$.items[*].id")).containsExactly(second, id);
		assertThat(admin.get(URL + "?status=DONE").<List<String>>json("$.items[*].id")).containsExactly(id);
		assertThat(admin.get(URL + "?tenantId=" + UUID.randomUUID()).<Integer>json("$.totalItems")).isZero();
		assertThat(((Number) TestPostgres.scalar(
				"SELECT count(*) FROM platform.audit_events WHERE target_type = 'support_case' AND tenant_id = ?", a.id())).intValue()).isEqualTo(3);
		assertThat(((Number) TestPostgres.scalar("SELECT count(*) FROM platform.audit_events WHERE target_type = 'support_case' "
				+ "AND coalesce(old_value, '') || coalesce(new_value, '') !~ '^[A-Z_]+$'")).intValue()).isZero();
	}

	@Test
	@DisplayName("Chỉ quản trị platform; dữ liệu sai bị từ chối; runtime không sửa hay xóa được ghi chú")
	void shouldGuard() throws Exception {
		TestHttpClient owner = loggedIn("chu.a@example.com");
		assertThat(owner.get(URL).status()).isEqualTo(403);
		assertThat(owner.post(URL, "{\"tenantId\":\"" + a.id() + "\",\"title\":\"x\"}").status()).isEqualTo(403);
		assertThat(new TestHttpClient(port).get(URL).status()).isEqualTo(401);

		assertThat(admin.post(URL, "{\"tenantId\":\"" + a.id() + "\",\"title\":\"   \"}").status()).isEqualTo(400);
		assertThat(admin.post(URL, "{\"tenantId\":\"" + a.id() + "\",\"title\":\"" + "x".repeat(201) + "\"}").status()).isEqualTo(400);
		assertThat(admin.post(URL, "{\"tenantId\":\"" + UUID.randomUUID() + "\",\"title\":\"x\"}").status()).isEqualTo(404);
		assertThat(admin.get(URL + "/" + UUID.randomUUID()).status()).isEqualTo(404);
		assertThat(admin.post(URL + "/" + UUID.randomUUID() + "/notes", "{\"body\":\"x\"}").status()).isEqualTo(404);
		assertThat(admin.get(URL + "?status=KHAC").status()).isEqualTo(400);

		try (Connection runtime = TestPostgres.connect(TestPostgres.PLATFORM_USER, TestPostgres.PLATFORM_PW);
				java.sql.Statement statement = runtime.createStatement()) {
			assertThatThrownBy(() -> statement.executeUpdate("UPDATE platform.support_notes SET body = 'x'")).isInstanceOf(SQLException.class)
					.hasMessageContaining("permission denied");
			assertThatThrownBy(() -> statement.executeUpdate("DELETE FROM platform.support_cases")).isInstanceOf(SQLException.class)
					.hasMessageContaining("permission denied");
		}
	}

	private TestHttpClient loggedIn(String identifier) throws Exception {
		TestHttpClient client = new TestHttpClient(port);
		client.get("/api/v1/auth/csrf");
		assertThat(client.post("/api/v1/auth/login", "{\"identifier\":\"" + identifier + "\",\"password\":\"" + PASSWORD + "\"}").status()).isEqualTo(200);
		return client;
	}

}
