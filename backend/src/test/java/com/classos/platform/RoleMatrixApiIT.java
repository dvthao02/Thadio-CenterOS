package com.classos.platform;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.SQLException;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;

import com.classos.identity.account.UserService;
import com.classos.support.AbstractIntegrationTest;
import com.classos.support.RbacFixtures;
import com.classos.support.TestHttpClient;
import com.classos.support.TestHttpClient.Response;
import com.classos.support.TestPostgres;

/** Bảng vai trò và quyền cho quản trị: chỉ xem, đúng quyền, đúng dữ liệu trong DB. */
class RoleMatrixApiIT extends AbstractIntegrationTest {

	private static final String PASSWORD = "mat-khau-dung-123";
	private static final String PATH = "/api/v1/platform/roles";

	@Value("${local.server.port}")
	private int port;

	@Autowired
	private UserService userService;

	@BeforeEach
	void setUp() throws SQLException {
		TestPostgres.clearIdentity();
		TestPostgres.clearTenants();
		RbacFixtures.grantPlatformAdmin(userService.createUser("admin@example.com", null, "Quản trị", PASSWORD).getId());
		userService.createUser("khac@example.com", null, "Người khác", PASSWORD);
	}

	@Test
	@DisplayName("Chưa đăng nhập 401, tài khoản thường 403")
	void shouldRequirePlatformPermission() throws Exception {
		assertThat(new TestHttpClient(port).get(PATH).status()).isEqualTo(401);
		assertThat(loggedIn("khac@example.com").get(PATH).status()).isEqualTo(403);
	}

	@Test
	@DisplayName("Trả đủ vai, phạm vi và quyền; không vai tổ chức nào có quyền platform")
	void shouldReturnRolePermissionMatrix() throws Exception {
		Response matrix = loggedIn("admin@example.com").get(PATH);

		assertThat(matrix.status()).isEqualTo(200);
		assertThat(matrix.<List<String>>json("$.roles[*].code"))
				.containsExactlyInAnyOrder("OWNER", "MANAGER", "TEACHER", "ACCOUNTANT", "GUARDIAN", "PLATFORM_ADMIN");
		assertThat(matrix.<List<List<String>>>json("$.roles[?(@.code == 'TEACHER')].permissions").get(0))
				.containsExactlyInAnyOrder("branch.read", "student.read", "class.read", "attendance.read", "attendance.write");
		assertThat(matrix.<List<String>>json("$.roles[?(@.code == 'TEACHER')].dataScope")).containsExactly("ASSIGNED_CLASSES");
		assertThat(matrix.<List<String>>json("$.roles[?(@.scope == 'TENANT')].permissions[*]"))
				.noneMatch(code -> code.startsWith("platform."));
		assertThat(matrix.<List<String>>json("$.permissions[*].code")).contains("payment.record", "platform.audit.read");
	}

	private TestHttpClient loggedIn(String email) throws Exception {
		TestHttpClient client = new TestHttpClient(port);
		client.get("/api/v1/auth/csrf");
		Response login = client.post("/api/v1/auth/login",
				"{\"identifier\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}");
		assertThat(login.status()).isEqualTo(200);
		return client;
	}

}
