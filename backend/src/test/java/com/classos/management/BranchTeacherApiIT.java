package com.classos.management;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.SQLException;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;

import com.classos.identity.account.UserService;
import com.classos.identity.membership.MembershipService;
import com.classos.identity.membership.TenantRole;
import com.classos.support.AbstractTenantIT;
import com.classos.support.TestHttpClient;
import com.classos.support.TestHttpClient.Response;
import com.classos.support.TestPostgres;

/** TASK-014: API chi nhánh và giáo viên qua HTTP thật: quyền theo role, cách ly tenant, khóa lạc quan, lưu trữ. */
class BranchTeacherApiIT extends AbstractTenantIT {

	private static final String PASSWORD = "mat-khau-dung-123";

	@Value("${local.server.port}")
	private int port;

	@Autowired
	private UserService userService;

	@Autowired
	private MembershipService membershipService;

	private ProvisionedTenant a;
	private ProvisionedTenant b;

	@BeforeEach
	void setUp() throws SQLException {
		TestPostgres.clearIdentity();
		TestPostgres.clearTenants();
		a = provisionTenant("to-chuc-a", "chu.a@example.com");
		b = provisionTenant("to-chuc-b", "chu.b@example.com");
	}

	// ---------- Chi nhánh ----------

	@Test
	@DisplayName("Chủ xem được chi nhánh mặc định duy nhất của tổ chức mình và đổi tên có kiểm tra phiên bản; phiên bản cũ nhận 409")
	void shouldListAndRenameDefaultBranch() throws Exception {
		TestHttpClient owner = loggedIn("chu.a@example.com");

		Response list = owner.get(branches(a));
		assertThat(list.status()).isEqualTo(200);
		assertThat(list.<List<String>>json("$[*].name")).containsExactly("Chi nhánh chính");
		assertThat(list.<Boolean>json("$[0].isDefault")).isTrue();
		String id = list.json("$[0].id");
		int version = list.json("$[0].version");

		Response renamed = owner.patch(branches(a) + "/" + id, "{\"name\":\"  Cơ sở Quận 1  \",\"version\":" + version + "}");
		assertThat(renamed.status()).isEqualTo(200);
		assertThat(renamed.<String>json("$.name")).isEqualTo("Cơ sở Quận 1");
		assertThat(renamed.<Integer>json("$.version")).isEqualTo(version + 1);

		Response stale = owner.patch(branches(a) + "/" + id, "{\"name\":\"Tên khác\",\"version\":" + version + "}");
		assertThat(stale.status()).isEqualTo(409);
		assertThat(stale.<String>json("$.code")).isEqualTo("RESOURCE_CONFLICT");

		assertThat(owner.patch(branches(a) + "/" + UUID.randomUUID(), "{\"name\":\"X\",\"version\":0}").status()).isEqualTo(404);
		assertThat(owner.patch(branches(a) + "/" + id, "{\"name\":\"   \",\"version\":" + (version + 1) + "}").status()).isEqualTo(400);
	}

	@Test
	@DisplayName("Đổi tên chi nhánh ở tổ chức A không đổi gì ở tổ chức B (dù cùng cấu trúc), và chủ A không sửa được chi nhánh của B")
	void shouldNotTouchOtherTenantBranches() throws Exception {
		TestHttpClient ownerA = loggedIn("chu.a@example.com");
		String idA = ownerA.get(branches(a)).json("$[0].id");
		ownerA.patch(branches(a) + "/" + idA, "{\"name\":\"Của A\",\"version\":0}");

		assertThat(loggedIn("chu.b@example.com").get(branches(b)).<List<String>>json("$[*].name")).containsExactly("Chi nhánh chính");
		String idB = loggedIn("chu.b@example.com").get(branches(b)).json("$[0].id");
		// Chủ A gọi API của B bằng id của B: 404 như người ngoài (SEC-002).
		assertThat(ownerA.patch(branches(b) + "/" + idB, "{\"name\":\"Chiếm\",\"version\":0}").status()).isEqualTo(404);
		// Chủ A gọi API của A nhưng với id chi nhánh của B: không tìm thấy trong schema A.
		assertThat(ownerA.patch(branches(a) + "/" + idB, "{\"name\":\"Chiếm\",\"version\":0}").status()).isEqualTo(404);
		assertThat(loggedIn("chu.b@example.com").get(branches(b)).<List<String>>json("$[*].name")).containsExactly("Chi nhánh chính");
	}

	// ---------- Giáo viên ----------

	@Test
	@DisplayName("Tạo, xem, sửa, lưu trữ, khôi phục giáo viên; id do DB sinh (UUID v7); không lộ userId; trường trống thành null")
	void shouldManageTeacherLifecycle() throws Exception {
		TestHttpClient owner = loggedIn("chu.a@example.com");

		Response created = owner.post(teachers(a), "{\"fullName\":\"  Nguyễn Thị Lan  \",\"phone\":\"0901234567\",\"email\":\"lan@example.com\"}");
		assertThat(created.status()).isEqualTo(201);
		assertThat(created.<String>json("$.fullName")).isEqualTo("Nguyễn Thị Lan");
		assertThat(created.<String>json("$.status")).isEqualTo("ACTIVE");
		assertThat(created.body()).doesNotContain("userId");
		String id = created.json("$.id");
		assertThat(UUID.fromString(id).version()).isEqualTo(7);

		Response updated = owner.patch(teachers(a) + "/" + id,
				"{\"fullName\":\"Nguyễn Thị Lan Anh\",\"phone\":\"\",\"email\":null,\"version\":" + created.<Integer>json("$.version") + "}");
		assertThat(updated.status()).isEqualTo(200);
		assertThat(updated.<String>json("$.fullName")).isEqualTo("Nguyễn Thị Lan Anh");
		assertThat((Object) updated.json("$.phone")).isNull();
		assertThat((Object) updated.json("$.email")).isNull();

		Response archived = owner.post(teachers(a) + "/" + id + "/archive", "{}");
		assertThat(archived.status()).isEqualTo(200);
		assertThat(archived.<String>json("$.status")).isEqualTo("ARCHIVED");
		assertThat(owner.post(teachers(a) + "/" + id + "/archive", "{}").status()).isEqualTo(409);
		int archivedVersion = archived.json("$.version");
		assertThat(owner.patch(teachers(a) + "/" + id, "{\"fullName\":\"Sửa khi đã lưu trữ\",\"version\":" + archivedVersion + "}").status()).isEqualTo(409);

		assertThat(owner.get(teachers(a) + "?status=ACTIVE").<List<String>>json("$.items[*].id")).doesNotContain(id);
		assertThat(owner.get(teachers(a) + "?status=ARCHIVED").<List<String>>json("$.items[*].id")).containsExactly(id);

		Response restored = owner.post(teachers(a) + "/" + id + "/restore", "{}");
		assertThat(restored.status()).isEqualTo(200);
		assertThat(restored.<String>json("$.status")).isEqualTo("ACTIVE");
		assertThat(owner.post(teachers(a) + "/" + id + "/restore", "{}").status()).isEqualTo(409);
		assertThat(owner.get(teachers(a) + "/" + id).status()).isEqualTo(200);
	}

	@Test
	@DisplayName("Dữ liệu sai bị từ chối 400: tên trống/quá dài, email sai, điện thoại quá ngắn, phân trang ngoài giới hạn, trạng thái lạ")
	void shouldRejectInvalidTeacherInput() throws Exception {
		TestHttpClient owner = loggedIn("chu.a@example.com");

		assertThat(owner.post(teachers(a), "{\"fullName\":\"\"}").status()).isEqualTo(400);
		assertThat(owner.post(teachers(a), "{\"fullName\":\"" + "a".repeat(151) + "\"}").status()).isEqualTo(400);
		assertThat(owner.post(teachers(a), "{\"fullName\":\"Lan\",\"email\":\"khong-phai-email\"}").status()).isEqualTo(400);
		assertThat(owner.post(teachers(a), "{\"fullName\":\"Lan\",\"phone\":\"123\"}").status()).isEqualTo(400);
		assertThat(owner.post(teachers(a), "{}").status()).isEqualTo(400);
		assertThat(owner.get(teachers(a) + "?size=101").status()).isEqualTo(400);
		assertThat(owner.get(teachers(a) + "?page=-1").status()).isEqualTo(400);
		assertThat(owner.get(teachers(a) + "?status=LA").status()).isEqualTo(400);
		assertThat(owner.get(teachers(a) + "/khong-phai-uuid").status()).isEqualTo(400);
		assertThat(owner.get(teachers(a) + "/" + UUID.randomUUID()).status()).isEqualTo(404);
	}

	@Test
	@DisplayName("Phân trang giáo viên: sắp theo tên, tổng số đúng, trang cuối không đủ")
	void shouldPaginateTeachers() throws Exception {
		TestHttpClient owner = loggedIn("chu.a@example.com");
		for (String name : List.of("Châu", "An", "Bình")) {
			assertThat(owner.post(teachers(a), "{\"fullName\":\"" + name + "\"}").status()).isEqualTo(201);
		}

		Response first = owner.get(teachers(a) + "?size=2&page=0");
		Response second = owner.get(teachers(a) + "?size=2&page=1");

		assertThat(first.<List<String>>json("$.items[*].fullName")).containsExactly("An", "Bình");
		assertThat(second.<List<String>>json("$.items[*].fullName")).containsExactly("Châu");
		assertThat(first.<Integer>json("$.totalItems")).isEqualTo(3);
	}

	@Test
	@DisplayName("Hai lần sửa cùng phiên bản đồng thời: đúng một thành công, một nhận 409; hai lần lưu trữ đồng thời: đúng một thành công")
	void shouldResolveConcurrentWritesWithOptimisticLocking() throws Exception {
		TestHttpClient owner1 = loggedIn("chu.a@example.com");
		TestHttpClient owner2 = loggedIn("chu.a@example.com");
		Response created = owner1.post(teachers(a), "{\"fullName\":\"Lan\"}");
		String id = created.json("$.id");
		int version = created.json("$.version");

		ExecutorService pool = Executors.newFixedThreadPool(2);
		try {
			List<Callable<Integer>> edits = List.of(
					() -> owner1.patch(teachers(a) + "/" + id, "{\"fullName\":\"Bản 1\",\"version\":" + version + "}").status(),
					() -> owner2.patch(teachers(a) + "/" + id, "{\"fullName\":\"Bản 2\",\"version\":" + version + "}").status());
			assertThat(statuses(pool, edits)).containsExactlyInAnyOrder(200, 409);

			List<Callable<Integer>> archives = List.of(
					() -> owner1.post(teachers(a) + "/" + id + "/archive", "{}").status(),
					() -> owner2.post(teachers(a) + "/" + id + "/archive", "{}").status());
			assertThat(statuses(pool, archives)).containsExactlyInAnyOrder(200, 409);
		}
		finally {
			pool.shutdownNow();
		}
	}

	// ---------- Quyền và cách ly ----------

	@Test
	@DisplayName("Giáo viên (TEACHER) xem được chi nhánh nhưng không xem danh bạ giáo viên và không tạo/sửa/lưu trữ/đổi tên chi nhánh; kế toán không xem giáo viên")
	void shouldEnforceRolePermissions() throws Exception {
		TestHttpClient owner = loggedIn("chu.a@example.com");
		Response created = owner.post(teachers(a), "{\"fullName\":\"Lan\"}");
		String id = created.json("$.id");
		String branchId = owner.get(branches(a)).json("$[0].id");

		grant(a, "gv@example.com", TenantRole.TEACHER);
		grant(a, "kt@example.com", TenantRole.ACCOUNTANT);
		grant(a, "ql@example.com", TenantRole.MANAGER);
		TestHttpClient teacher = loggedIn("gv@example.com");
		TestHttpClient accountant = loggedIn("kt@example.com");
		TestHttpClient manager = loggedIn("ql@example.com");

		assertThat(teacher.get(branches(a)).status()).isEqualTo(200);
		assertThat(teacher.get(teachers(a)).status()).isEqualTo(403); // V006: chưa có phân công lớp để lọc phạm vi
		assertThat(teacher.get(teachers(a) + "/" + id).status()).isEqualTo(403);
		assertThat(teacher.post(teachers(a), "{\"fullName\":\"X\"}").status()).isEqualTo(403);
		assertThat(teacher.patch(teachers(a) + "/" + id, "{\"fullName\":\"X\",\"version\":0}").status()).isEqualTo(403);
		assertThat(teacher.post(teachers(a) + "/" + id + "/archive", "{}").status()).isEqualTo(403);
		assertThat(teacher.post(teachers(a) + "/" + id + "/restore", "{}").status()).isEqualTo(403);
		assertThat(teacher.patch(branches(a) + "/" + branchId, "{\"name\":\"X\",\"version\":0}").status()).isEqualTo(403);

		assertThat(accountant.get(branches(a)).status()).isEqualTo(200);
		assertThat(accountant.get(teachers(a)).status()).isEqualTo(403);

		assertThat(manager.post(teachers(a), "{\"fullName\":\"Do quản lý tạo\"}").status()).isEqualTo(201);
		assertThat(manager.patch(branches(a) + "/" + branchId, "{\"name\":\"Quản lý đổi\",\"version\":0}").status()).isEqualTo(200);
	}

	@Test
	@DisplayName("Chưa đăng nhập 401; tổ chức A và B có giáo viên riêng (cùng tên cũng không lẫn); chủ A không đọc/sửa giáo viên của B dù biết id")
	void shouldIsolateTeachersBetweenTenants() throws Exception {
		TestHttpClient anonymous = new TestHttpClient(port);
		anonymous.get("/api/v1/auth/csrf");
		assertThat(anonymous.get(teachers(a)).status()).isEqualTo(401);
		assertThat(anonymous.post(teachers(a), "{\"fullName\":\"X\"}").status()).isEqualTo(401);

		TestHttpClient ownerA = loggedIn("chu.a@example.com");
		TestHttpClient ownerB = loggedIn("chu.b@example.com");
		String idA = ownerA.post(teachers(a), "{\"fullName\":\"Trùng tên\"}").json("$.id");
		String idB = ownerB.post(teachers(b), "{\"fullName\":\"Trùng tên\"}").json("$.id");

		assertThat(ownerA.get(teachers(a)).<List<String>>json("$.items[*].id")).containsExactly(idA);
		assertThat(ownerB.get(teachers(b)).<List<String>>json("$.items[*].id")).containsExactly(idB);
		assertThat(ownerA.get(teachers(b)).status()).isEqualTo(404);
		assertThat(ownerA.post(teachers(b) + "/" + idB + "/archive", "{}").status()).isEqualTo(404);
		// Đúng tổ chức, nhưng id của tổ chức khác: không có trong schema này.
		assertThat(ownerA.get(teachers(a) + "/" + idB).status()).isEqualTo(404);
		assertThat(ownerA.post(teachers(a) + "/" + idB + "/archive", "{}").status()).isEqualTo(404);
		assertThat(ownerB.get(teachers(b) + "/" + idB).<String>json("$.status")).isEqualTo("ACTIVE");
	}

	@Test
	@DisplayName("Tạm khóa tổ chức: API giáo viên và chi nhánh trả 403 TENANT_UNAVAILABLE")
	void shouldRefuseSuspendedTenant() throws Exception {
		TestHttpClient owner = loggedIn("chu.a@example.com");
		assertThat(owner.get(teachers(a)).status()).isEqualTo(200);
		TestPostgres.execute("UPDATE platform.tenants SET status = 'SUSPENDED' WHERE id = ?", a.id());

		Response response = owner.get(teachers(a));

		assertThat(response.status()).isEqualTo(403);
		assertThat(response.<String>json("$.code")).isEqualTo("TENANT_UNAVAILABLE");
		assertThat(owner.get(branches(a)).status()).isEqualTo(403);
	}

	private void grant(ProvisionedTenant tenant, String email, TenantRole role) {
		UUID userId = userService.createUser(email, null, email, PASSWORD).getId();
		membershipService.grant(tenant.id(), userId, Set.of(role));
	}

	private static List<Integer> statuses(ExecutorService pool, List<Callable<Integer>> calls) throws Exception {
		List<Future<Integer>> futures = pool.invokeAll(calls);
		List<Integer> result = new java.util.ArrayList<>();
		for (Future<Integer> future : futures) {
			result.add(future.get());
		}
		return result;
	}

	private TestHttpClient loggedIn(String email) throws Exception {
		TestHttpClient client = new TestHttpClient(port);
		client.get("/api/v1/auth/csrf");
		Response login = client.post("/api/v1/auth/login", "{\"identifier\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}");
		assertThat(login.status()).isEqualTo(200);
		return client;
	}

	private static String branches(ProvisionedTenant tenant) {
		return "/api/v1/tenants/" + tenant.id() + "/branches";
	}

	private static String teachers(ProvisionedTenant tenant) {
		return "/api/v1/tenants/" + tenant.id() + "/teachers";
	}

}
