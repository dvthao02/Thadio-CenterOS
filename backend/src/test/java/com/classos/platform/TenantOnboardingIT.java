package com.classos.platform;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;

import com.classos.identity.account.UserService;
import com.classos.platform.provisioning.TenantProvisioningService;
import com.classos.support.AbstractIntegrationTest;
import com.classos.support.RbacFixtures;
import com.classos.support.TestHttpClient;
import com.classos.support.TestHttpClient.Response;
import com.classos.support.TestPostgres;

/** PA-03 qua HTTP thật + PostgreSQL thật: đưa khách mới vào, sửa hồ sơ, tìm và sắp xếp. */
class TenantOnboardingIT extends AbstractIntegrationTest {

	private static final String PASSWORD = "mat-khau-dung-123";
	private static final String BASE = "/api/v1/platform/tenants";

	@Value("${local.server.port}")
	private int port;

	@Autowired
	private UserService userService;

	@Autowired
	private TenantProvisioningService provisioning;

	private TestHttpClient admin;

	@BeforeEach
	void setUp() throws Exception {
		TestPostgres.clearIdentity();
		TestPostgres.clearTenants();
		UUID adminId = userService.createUser("admin@example.com", null, "Quản trị", PASSWORD).getId();
		RbacFixtures.grantPlatformAdmin(adminId);
		admin = loggedIn("admin@example.com", PASSWORD);
	}

	@Test
	@DisplayName("Khách mới đi trọn đường: tạo tổ chức kèm tài khoản chủ, cấp link, chủ đặt mật khẩu và vào được tổ chức")
	void shouldOnboardNewCustomerWithoutCommandLine() throws Exception {
		Response created = create("trung-tam-moi", "Trung tâm mới", "0912 345 678", "Cô Mai");

		assertThat(created.status()).isEqualTo(201);
		assertThat(created.<List<String>>json("$.owners[*].displayName")).containsExactly("Cô Mai");
		assertThat(created.<Boolean>json("$.owners[0].hasSignedIn")).isFalse();
		assertThat(created.body()).doesNotContain("912345678").doesNotContain("password");
		UUID tenantId = UUID.fromString(created.json("$.id"));
		UUID ownerId = UUID.fromString(created.json("$.owners[0].userId"));
		assertThat(count("SELECT count(*) FROM platform.users WHERE id = ? AND phone_e164 = '+84912345678'", ownerId)).isEqualTo(1);
		assertThat(count("SELECT count(*) FROM platform.audit_events WHERE action = 'user.created' AND target_id = ? AND tenant_id = ?", ownerId, tenantId)).isEqualTo(1);
		assertThat(provisioning.processNext()).isTrue();

		String token = admin.post("/api/v1/platform/users/" + ownerId + "/password-link", "{}").json("$.token");
		TestHttpClient anonymous = new TestHttpClient(port);
		anonymous.get("/api/v1/auth/csrf");
		assertThat(anonymous.post("/api/v1/auth/password-link", "{\"token\":\"" + token + "\",\"newPassword\":\"" + PASSWORD + "\"}").status())
				.isEqualTo(204);

		TestHttpClient owner = loggedIn("0912345678", PASSWORD);
		assertThat(owner.get("/api/v1/auth/memberships").<List<String>>json("$[*].tenantId")).containsExactly(tenantId.toString());
		assertThat(admin.get(BASE + "/" + tenantId).<Boolean>json("$.owners[0].hasSignedIn")).isTrue();
	}

	@Test
	@DisplayName("Chủ chưa có tài khoản mà không gửi tên, hoặc định danh sai, thì không tạo gì")
	void shouldCreateNothingWhenOwnerCannotBeCreated() throws Exception {
		assertThat(create("lop-a", "Lớp A", "moi@example.com", null).status()).isEqualTo(404);
		assertThat(create("lop-a", "Lớp A", "moi@example.com", "   ").status()).isEqualTo(404);
		assertThat(create("lop-a", "Lớp A", "khong-phai-so", "Cô Mai").status()).isEqualTo(400);

		assertThat(count("SELECT count(*) FROM platform.tenants")).isZero();
		assertThat(count("SELECT count(*) FROM platform.users")).isEqualTo(1);
	}

	@Test
	@DisplayName("Gửi hai lần (cả đồng thời) chỉ tạo một tổ chức và một tài khoản chủ")
	void shouldNotDuplicateWhenSubmittedTwice() throws Exception {
		TestHttpClient second = loggedIn("admin@example.com", PASSWORD);
		ExecutorService pool = Executors.newFixedThreadPool(2);
		CountDownLatch start = new CountDownLatch(1);
		List<Future<Integer>> results = new ArrayList<>();
		for (TestHttpClient client : List.of(admin, second)) {
			results.add(pool.submit(() -> {
				start.await();
				return client.post(BASE, createBody("lop-trung", "Lớp trùng", "moi@example.com", "Cô Mai")).status();
			}));
		}
		start.countDown();
		List<Integer> statuses = new ArrayList<>();
		for (Future<Integer> result : results) {
			statuses.add(result.get());
		}
		pool.shutdown();

		assertThat(statuses).containsExactlyInAnyOrder(201, 409);
		assertThat(create("lop-trung", "Lớp trùng", "moi@example.com", "Cô Mai").status()).isEqualTo(409);
		assertThat(count("SELECT count(*) FROM platform.tenants")).isEqualTo(1);
		assertThat(count("SELECT count(*) FROM platform.users WHERE email = 'moi@example.com'")).isEqualTo(1);
	}

	@Test
	@DisplayName("Chủ đã có tài khoản thì gắn vào, không đổi tên hay mật khẩu; tài khoản bị khóa thì 409 và không tạo gì")
	void shouldReuseExistingAccountAndRefuseDisabledOne() throws Exception {
		userService.createUser("chu@example.com", null, "Tên thật", PASSWORD);
		userService.createUser("khoa@example.com", null, "Bị khóa", PASSWORD);
		TestPostgres.execute("UPDATE platform.users SET status = 'DISABLED' WHERE email = 'khoa@example.com'");

		Response refused = create("lop-cu", "Lớp cũ", "chu@example.com", "Tên khác");
		assertThat(refused.status()).isEqualTo(409);
		assertThat(refused.<String>json("$.code")).isEqualTo("ACCOUNT_EXISTS");
		assertThat(count("SELECT count(*) FROM platform.tenants")).isZero();
		Response reused = admin.post(BASE, createBody("lop-cu", "Lớp cũ", "chu@example.com", "Tên khác").replace("}", ",\"useExistingAccount\":true}"));
		assertThat(reused.status()).isEqualTo(201);
		assertThat(reused.<List<String>>json("$.owners[*].displayName")).containsExactly("Tên thật");
		loggedIn("chu@example.com", PASSWORD);

		assertThat(create("lop-khoa", "Lớp khóa", "khoa@example.com", "Ai đó").status()).isEqualTo(409);
		assertThat(count("SELECT count(*) FROM platform.tenants")).isEqualTo(1);
	}

	@Test
	@DisplayName("Tài khoản nhân viên ClassOS không làm chủ được khi tạo trung tâm, kể cả khi xác nhận dùng tài khoản có sẵn (ADR-025)")
	void shouldRefusePlatformAccountAsOwner() throws Exception {
		Response refused = admin.post(BASE,
				createBody("lop-noi-bo", "Lớp nội bộ", "admin@example.com", null).replace("}", ",\"useExistingAccount\":true}"));

		assertThat(refused.status()).isEqualTo(409);
		assertThat(refused.<String>json("$.code")).isEqualTo("RESOURCE_CONFLICT");
		assertThat(count("SELECT count(*) FROM platform.tenants")).isZero();
	}

	@Test
	@DisplayName("Sửa tên và liên hệ: đúng phiên bản mới ghi; audit không chứa liên hệ; đã lưu trữ thì không sửa được")
	void shouldUpdateProfileSafely() throws Exception {
		Response created = create("lop-sua", "Tên cũ", "chu@example.com", "Chủ");
		String id = created.json("$.id");
		int version = created.json("$.version");
		String schema = (String) TestPostgres.scalar("SELECT schema_name FROM platform.tenants WHERE slug = 'lop-sua'");

		Response updated = admin.patch(BASE + "/" + id, updateBody("Tên mới", "Anh Bình", "028 3812 3456", "LienHe@Example.com", version));
		assertThat(updated.status()).isEqualTo(200);
		assertThat(updated.<String>json("$.name")).isEqualTo("Tên mới");
		assertThat(updated.<String>json("$.slug")).isEqualTo("lop-sua");
		assertThat(updated.<String>json("$.contactPhone")).isEqualTo("028 3812 3456");
		assertThat(updated.<String>json("$.contactEmail")).isEqualTo("lienhe@example.com");
		assertThat(TestPostgres.scalar("SELECT schema_name FROM platform.tenants WHERE slug = 'lop-sua'")).isEqualTo(schema);

		assertThat(admin.patch(BASE + "/" + id, updateBody("Ghi đè", "", "", "", version)).status()).isEqualTo(409);
		int next = updated.json("$.version");
		assertThat(admin.patch(BASE + "/" + id, updateBody("Tên mới", "", "abc", "", next)).status()).isEqualTo(400);
		assertThat(admin.patch(BASE + "/" + id, updateBody("Tên mới", "", "", "sai-email", next)).status()).isEqualTo(400);
		assertThat(admin.patch(BASE + "/" + id, updateBody("  ", "", "", "", next)).status()).isEqualTo(400);

		Response cleared = admin.patch(BASE + "/" + id, updateBody("Tên mới", "", "", "", next));
		assertThat(cleared.<Object>json("$.contactPhone")).isNull();
		assertThat(count("SELECT count(*) FROM platform.audit_events WHERE action = 'tenant.updated'")).isEqualTo(2);
		assertThat(count("SELECT count(*) FROM platform.audit_events WHERE coalesce(old_value, '') || coalesce(new_value, '') ~* '3812|lienhe|Bình'")).isZero();

		TestPostgres.execute("UPDATE platform.tenants SET status = 'ARCHIVED' WHERE slug = 'lop-sua'");
		int last = cleared.json("$.version");
		assertThat(admin.patch(BASE + "/" + id, updateBody("Sửa nữa", "", "", "", last)).status()).isEqualTo(409);
	}

	@Test
	@DisplayName("Người không phải quản trị platform (kể cả chủ tổ chức) không sửa được hồ sơ tổ chức")
	void shouldRejectNonAdminUpdate() throws Exception {
		userService.createUser("chu@example.com", null, "Chủ", PASSWORD);
		String id = admin.post(BASE, createBody("lop-quyen", "Lớp quyền", "chu@example.com", null).replace("}", ",\"useExistingAccount\":true}")).json("$.id");

		Response response = loggedIn("chu@example.com", PASSWORD).patch(BASE + "/" + id, updateBody("Chiếm", "", "", "", 0));

		assertThat(response.status()).isEqualTo(403);
		assertThat(count("SELECT count(*) FROM platform.tenants WHERE name = 'Lớp quyền'")).isEqualTo(1);
	}

	@Test
	@DisplayName("Tìm theo tên (cả không dấu), chủ, số điện thoại, liên hệ; ký tự đại diện chỉ là chữ thường; sắp theo danh sách cố định")
	void shouldSearchAndSort() throws Exception {
		Response first = create("trung-tam-anh-ngu", "Trung tâm Anh ngữ", "0901234567", "Cô Lan");
		create("lop-toan", "Lớp Toán", "thay.hung@example.com", "Thầy Hùng");
		admin.patch(BASE + "/" + first.json("$.id"), updateBody("Trung tâm Anh ngữ", "Chị Ngân", "028 3999 0000", "", first.json("$.version")));

		assertThat(slugs("?q=Anh ngữ")).containsExactly("trung-tam-anh-ngu");
		assertThat(slugs("?q=trung tam")).containsExactly("trung-tam-anh-ngu");
		assertThat(slugs("?q=cô lan")).containsExactly("trung-tam-anh-ngu");
		assertThat(slugs("?q=0901234567")).containsExactly("trung-tam-anh-ngu");
		assertThat(slugs("?q=39990000")).containsExactly("trung-tam-anh-ngu");
		assertThat(slugs("?q=ngân")).containsExactly("trung-tam-anh-ngu");
		assertThat(slugs("?q=thay.hung@")).containsExactly("lop-toan");
		assertThat(slugs("?q=%25")).isEmpty();
		assertThat(slugs("?q=_")).isEmpty();
		assertThat(slugs("?q=Anh&status=ACTIVE")).isEmpty();
		assertThat(slugs("")).containsExactly("lop-toan", "trung-tam-anh-ngu");
		assertThat(slugs("?sort=OLDEST")).containsExactly("trung-tam-anh-ngu", "lop-toan");
		assertThat(slugs("?sort=NAME")).containsExactly("lop-toan", "trung-tam-anh-ngu");
		assertThat(slugs("?sort=RECENTLY_UPDATED")).containsExactly("trung-tam-anh-ngu", "lop-toan");

		Response page = admin.get(BASE + "?q=a&size=1&page=1&sort=OLDEST");
		assertThat(page.<Integer>json("$.totalItems")).isEqualTo(2);
		assertThat(page.<String>json("$.items[0].ownerName")).isEqualTo("Thầy Hùng");
		assertThat(page.<String>json("$.items[0].subscriptionState")).isEqualTo("TRIAL");
		assertThat(page.body()).doesNotContain("thay.hung").doesNotContain("contact").doesNotContain("schema");

		assertThat(admin.get(BASE + "?sort=schema_name").status()).isEqualTo(400);
		assertThat(admin.get(BASE + "?q=" + "a".repeat(101)).status()).isEqualTo(400);
	}

	private List<String> slugs(String query) throws Exception {
		Response response = admin.get(BASE + query.replace(" ", "%20"));
		assertThat(response.status()).as(query).isEqualTo(200);
		return response.json("$.items[*].slug");
	}

	private Response create(String slug, String name, String identifier, String ownerName) throws Exception {
		return admin.post(BASE, createBody(slug, name, identifier, ownerName));
	}

	private static String createBody(String slug, String name, String identifier, String ownerName) {
		return "{\"slug\":\"" + slug + "\",\"name\":\"" + name + "\",\"ownerIdentifier\":\"" + identifier + "\""
				+ (ownerName == null ? "" : ",\"ownerDisplayName\":\"" + ownerName + "\"") + "}";
	}

	private static String updateBody(String name, String contactName, String phone, String email, int version) {
		return "{\"name\":\"" + name + "\",\"contactName\":\"" + contactName + "\",\"contactPhone\":\"" + phone
				+ "\",\"contactEmail\":\"" + email + "\",\"version\":" + version + "}";
	}

	private TestHttpClient loggedIn(String identifier, String password) throws Exception {
		TestHttpClient client = new TestHttpClient(port);
		client.get("/api/v1/auth/csrf");
		Response response = client.post("/api/v1/auth/login", "{\"identifier\":\"" + identifier + "\",\"password\":\"" + password + "\"}");
		assertThat(response.status()).isEqualTo(200);
		return client;
	}

	private static int count(String sql, Object... params) throws SQLException {
		return ((Number) TestPostgres.scalar(sql, params)).intValue();
	}

}
