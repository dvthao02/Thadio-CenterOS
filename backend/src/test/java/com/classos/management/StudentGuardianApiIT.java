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

/** TASK-015: học viên, người giám hộ và liên kết giám hộ qua HTTP thật: quyền, phạm vi dữ liệu, cách ly tenant, ràng buộc, đồng thời. */
class StudentGuardianApiIT extends AbstractTenantIT {

	private static final String PASSWORD = "mat-khau-dung-123";

	@Value("${local.server.port}")
	private int port;

	@Autowired
	private UserService userService;

	@Autowired
	private MembershipService membershipService;

	private ProvisionedTenant a;
	private ProvisionedTenant b;
	private TestHttpClient ownerA;

	@BeforeEach
	void setUp() throws Exception {
		TestPostgres.clearIdentity();
		TestPostgres.clearTenants();
		a = provisionTenant("to-chuc-a", "chu.a@example.com");
		b = provisionTenant("to-chuc-b", "chu.b@example.com");
		ownerA = loggedIn("chu.a@example.com");
	}

	// ---------- Học viên ----------

	@Test
	@DisplayName("Vòng đời học viên: tạo, xem, sửa (khóa lạc quan), lưu trữ, khôi phục; id là UUID v7; trường trống thành null")
	void shouldManageStudentLifecycle() throws Exception {
		Response created = ownerA.post(students(a), "{\"fullName\":\"  Trần Văn Nam  \",\"birthDate\":\"2012-05-20\",\"phone\":\"0912345678\",\"email\":\"nam@example.com\",\"note\":\"Học lớp 6\"}");
		assertThat(created.status()).isEqualTo(201);
		assertThat(created.<String>json("$.fullName")).isEqualTo("Trần Văn Nam");
		assertThat(created.<String>json("$.birthDate")).isEqualTo("2012-05-20");
		assertThat(created.<String>json("$.status")).isEqualTo("ACTIVE");
		String id = created.json("$.id");
		assertThat(UUID.fromString(id).version()).isEqualTo(7);
		int version = created.json("$.version");

		Response updated = ownerA.patch(students(a) + "/" + id,
				"{\"fullName\":\"Trần Văn Nam\",\"birthDate\":null,\"phone\":\"\",\"email\":null,\"note\":\"  \",\"version\":" + version + "}");
		assertThat(updated.status()).isEqualTo(200);
		assertThat((Object) updated.json("$.birthDate")).isNull();
		assertThat((Object) updated.json("$.phone")).isNull();
		assertThat((Object) updated.json("$.note")).isNull();
		assertThat(ownerA.patch(students(a) + "/" + id, "{\"fullName\":\"Cũ\",\"version\":" + version + "}").status()).isEqualTo(409);

		Response archived = ownerA.post(students(a) + "/" + id + "/archive", "{}");
		assertThat(archived.<String>json("$.status")).isEqualTo("ARCHIVED");
		assertThat(ownerA.post(students(a) + "/" + id + "/archive", "{}").status()).isEqualTo(409);
		assertThat(ownerA.patch(students(a) + "/" + id, "{\"fullName\":\"Khi lưu trữ\",\"version\":" + archived.<Integer>json("$.version") + "}").status()).isEqualTo(409);
		assertThat(ownerA.get(students(a) + "?status=ACTIVE").<List<String>>json("$.items[*].id")).doesNotContain(id);
		assertThat(ownerA.post(students(a) + "/" + id + "/restore", "{}").<String>json("$.status")).isEqualTo("ACTIVE");
	}

	@Test
	@DisplayName("Dữ liệu sai bị từ chối 400: tên trống, ngày sinh ở tương lai, ghi chú quá dài, email sai, phân trang và từ khóa ngoài giới hạn")
	void shouldRejectInvalidStudentInput() throws Exception {
		assertThat(ownerA.post(students(a), "{\"fullName\":\"\"}").status()).isEqualTo(400);
		assertThat(ownerA.post(students(a), "{\"fullName\":\"An\",\"birthDate\":\"2999-01-01\"}").status()).isEqualTo(400);
		assertThat(ownerA.post(students(a), "{\"fullName\":\"An\",\"birthDate\":\"không-phải-ngày\"}").status()).isEqualTo(400);
		assertThat(ownerA.post(students(a), "{\"fullName\":\"An\",\"note\":\"" + "x".repeat(1001) + "\"}").status()).isEqualTo(400);
		assertThat(ownerA.post(students(a), "{\"fullName\":\"An\",\"email\":\"sai\"}").status()).isEqualTo(400);
		assertThat(ownerA.get(students(a) + "?size=0").status()).isEqualTo(400);
		assertThat(ownerA.get(students(a) + "?q=" + "a".repeat(101)).status()).isEqualTo(400);
		assertThat(ownerA.get(students(a) + "/" + UUID.randomUUID()).status()).isEqualTo(404);
	}

	@Test
	@DisplayName("Tìm theo tên không phân biệt hoa thường; ký tự đại diện % và _ do người dùng nhập không khớp mọi thứ; phân trang đúng")
	void shouldSearchAndPaginateStudents() throws Exception {
		for (String name : List.of("Lê Thị Lan", "Nguyễn Lan Anh", "Phạm Minh", "Cao 100% Điểm", "Tên_gạch")) {
			assertThat(ownerA.post(students(a), "{\"fullName\":\"" + name + "\"}").status()).isEqualTo(201);
		}

		assertThat(ownerA.get(students(a) + "?q=LAN").<List<String>>json("$.items[*].fullName")).containsExactly("Lê Thị Lan", "Nguyễn Lan Anh");
		assertThat(ownerA.get(students(a) + "?q=%25").<List<String>>json("$.items[*].fullName")).containsExactly("Cao 100% Điểm");
		assertThat(ownerA.get(students(a) + "?q=_").<List<String>>json("$.items[*].fullName")).containsExactly("Tên_gạch");
		assertThat(ownerA.get(students(a) + "?q=khong-co").<Integer>json("$.totalItems")).isZero();
		Response page = ownerA.get(students(a) + "?size=2&page=1");
		assertThat(page.<Integer>json("$.totalItems")).isEqualTo(5);
		assertThat(page.<List<String>>json("$.items")).hasSize(2);
	}

	// ---------- Quyền và phạm vi dữ liệu ----------

	@Test
	@DisplayName("Quyền theo role: kế toán xem học viên nhưng không tạo/sửa; giáo viên (phạm vi lớp) chưa thấy học viên nào cho tới khi có lọc theo lớp; không role nào ngoài OWNER/MANAGER chạm vào người giám hộ")
	void shouldEnforceRolePermissionsAndDataScope() throws Exception {
		String studentId = ownerA.post(students(a), "{\"fullName\":\"Học viên mẫu\"}").json("$.id");
		String guardianId = ownerA.post(guardians(a), "{\"fullName\":\"Phụ huynh mẫu\"}").json("$.id");
		grant(a, "kt@example.com", TenantRole.ACCOUNTANT);
		grant(a, "gv@example.com", TenantRole.TEACHER);
		grant(a, "ql@example.com", TenantRole.MANAGER);
		TestHttpClient accountant = loggedIn("kt@example.com");
		TestHttpClient teacher = loggedIn("gv@example.com");
		TestHttpClient manager = loggedIn("ql@example.com");

		assertThat(accountant.get(students(a) + "/" + studentId).status()).isEqualTo(200);
		assertThat(accountant.get(students(a)).<Integer>json("$.totalItems")).isEqualTo(1);
		assertThat(accountant.post(students(a), "{\"fullName\":\"X\"}").status()).isEqualTo(403);
		assertThat(accountant.post(students(a) + "/" + studentId + "/archive", "{}").status()).isEqualTo(403);
		assertThat(accountant.get(guardians(a)).status()).isEqualTo(403);
		assertThat(accountant.get(students(a) + "/" + studentId + "/guardians").status()).isEqualTo(403);

		// Giáo viên có student.read nhưng chỉ có phạm vi "lớp được phân công": đóng cửa tới TASK-016.
		assertThat(teacher.get(students(a)).status()).isEqualTo(200);
		assertThat(teacher.get(students(a)).<Integer>json("$.totalItems")).isZero();
		assertThat(teacher.get(students(a) + "/" + studentId).status()).isEqualTo(404);
		assertThat(teacher.post(students(a), "{\"fullName\":\"X\"}").status()).isEqualTo(403);
		assertThat(teacher.get(guardians(a)).status()).isEqualTo(403);

		assertThat(manager.get(guardians(a) + "/" + guardianId).status()).isEqualTo(200);
		assertThat(manager.post(students(a), "{\"fullName\":\"Do quản lý\"}").status()).isEqualTo(201);
	}

	@Test
	@DisplayName("Cách ly tenant: chủ A không thấy/sửa học viên và người giám hộ của B dù biết id; liên kết chéo tenant không tồn tại; chưa đăng nhập 401")
	void shouldIsolateTenants() throws Exception {
		TestHttpClient ownerB = loggedIn("chu.b@example.com");
		String studentB = ownerB.post(students(b), "{\"fullName\":\"Học viên của B\"}").json("$.id");
		String guardianB = ownerB.post(guardians(b), "{\"fullName\":\"Phụ huynh của B\"}").json("$.id");
		String studentA = ownerA.post(students(a), "{\"fullName\":\"Học viên của A\"}").json("$.id");

		assertThat(ownerA.get(students(a)).<List<String>>json("$.items[*].fullName")).containsExactly("Học viên của A");
		assertThat(ownerA.get(students(b)).status()).isEqualTo(404);
		assertThat(ownerA.get(students(a) + "/" + studentB).status()).isEqualTo(404);
		assertThat(ownerA.post(students(a) + "/" + studentB + "/archive", "{}").status()).isEqualTo(404);
		assertThat(ownerA.get(guardians(a) + "/" + guardianB).status()).isEqualTo(404);
		// Liên kết học viên của A với người giám hộ của B (id thật nhưng ở tenant khác): không tìm thấy trong schema A.
		assertThat(ownerA.put(students(a) + "/" + studentA + "/guardians/" + guardianB, "{\"relationship\":\"MOTHER\",\"isPrimary\":true}").status()).isEqualTo(404);
		assertThat(ownerB.get(students(b) + "/" + studentB).<String>json("$.status")).isEqualTo("ACTIVE");

		TestHttpClient anonymous = new TestHttpClient(port);
		anonymous.get("/api/v1/auth/csrf");
		assertThat(anonymous.get(students(a)).status()).isEqualTo(401);
		assertThat(anonymous.get(guardians(a)).status()).isEqualTo(401);
	}

	// ---------- Người giám hộ và liên kết ----------

	@Test
	@DisplayName("Vòng đời người giám hộ: tạo, sửa, lưu trữ, khôi phục; không lộ userId")
	void shouldManageGuardianLifecycle() throws Exception {
		Response created = ownerA.post(guardians(a), "{\"fullName\":\"Lê Thị Hoa\",\"phone\":\"0987654321\",\"email\":\"hoa@example.com\"}");
		assertThat(created.status()).isEqualTo(201);
		assertThat(created.body()).doesNotContain("userId");
		String id = created.json("$.id");

		Response updated = ownerA.patch(guardians(a) + "/" + id, "{\"fullName\":\"Lê Thị Hoa B\",\"phone\":\"\",\"version\":" + created.<Integer>json("$.version") + "}");
		assertThat(updated.status()).isEqualTo(200);
		assertThat((Object) updated.json("$.phone")).isNull();
		assertThat(ownerA.post(guardians(a) + "/" + id + "/archive", "{}").<String>json("$.status")).isEqualTo("ARCHIVED");
		assertThat(ownerA.post(guardians(a) + "/" + id + "/restore", "{}").<String>json("$.status")).isEqualTo("ACTIVE");
		assertThat(ownerA.get(guardians(a) + "?q=hoa%20b").<Integer>json("$.totalItems")).isEqualTo(1);
	}

	@Test
	@DisplayName("Liên kết giám hộ: nhiều người giám hộ, tối đa một người chính (đặt người mới thì người cũ mất cờ), thu hồi có hiệu lực và giữ lịch sử, liên kết lại khôi phục")
	void shouldLinkPrimaryAndRevokeGuardians() throws Exception {
		String student = ownerA.post(students(a), "{\"fullName\":\"Học viên\"}").json("$.id");
		String mother = ownerA.post(guardians(a), "{\"fullName\":\"Mẹ\"}").json("$.id");
		String father = ownerA.post(guardians(a), "{\"fullName\":\"Bố\"}").json("$.id");
		String path = students(a) + "/" + student + "/guardians";

		assertThat(ownerA.get(path).<List<Object>>json("$")).isEmpty();
		assertThat(ownerA.put(path + "/" + mother, "{\"relationship\":\"MOTHER\",\"isPrimary\":true}").status()).isEqualTo(200);
		Response both = ownerA.put(path + "/" + father, "{\"relationship\":\"FATHER\",\"isPrimary\":true}");
		assertThat(both.status()).isEqualTo(200);
		assertThat(both.<List<String>>json("$[?(@.isPrimary==true)].fullName")).containsExactly("Bố");
		assertThat(both.<List<String>>json("$[*].fullName")).containsExactlyInAnyOrder("Mẹ", "Bố");

		Response revoked = ownerA.post(path + "/" + father + "/revoke", "{}");
		assertThat(revoked.status()).isEqualTo(200);
		assertThat(revoked.<List<String>>json("$[?(@.status=='REVOKED')].fullName")).containsExactly("Bố");
		assertThat(revoked.<List<Boolean>>json("$[?(@.fullName=='Bố')].isPrimary")).containsExactly(false);
		assertThat(revoked.<List<String>>json("$[*].fullName")).containsExactly("Mẹ", "Bố");
		assertThat(ownerA.post(path + "/" + father + "/revoke", "{}").status()).isEqualTo(404);

		Response relinked = ownerA.put(path + "/" + father, "{\"relationship\":\"OTHER\",\"isPrimary\":false}");
		assertThat(relinked.<List<String>>json("$[?(@.status=='ACTIVE')].fullName")).containsExactlyInAnyOrder("Mẹ", "Bố");
		assertThat(relinked.<List<Object>>json("$[?(@.fullName=='Bố')].revokedAt").get(0)).isNull();
		assertThat(ownerA.put(path + "/" + mother, "{\"relationship\":\"KHONG_CO\",\"isPrimary\":false}").status()).isEqualTo(400);
		assertThat(ownerA.put(path + "/" + UUID.randomUUID(), "{\"relationship\":\"OTHER\",\"isPrimary\":false}").status()).isEqualTo(404);
		assertThat(ownerA.get(students(a) + "/" + UUID.randomUUID() + "/guardians").status()).isEqualTo(404);
	}

	@Test
	@DisplayName("Không liên kết được học viên hoặc người giám hộ đã lưu trữ (409)")
	void shouldNotLinkArchivedRecords() throws Exception {
		String student = ownerA.post(students(a), "{\"fullName\":\"Học viên\"}").json("$.id");
		String guardian = ownerA.post(guardians(a), "{\"fullName\":\"Người giám hộ\"}").json("$.id");
		String path = students(a) + "/" + student + "/guardians/" + guardian;
		ownerA.post(guardians(a) + "/" + guardian + "/archive", "{}");
		assertThat(ownerA.put(path, "{\"relationship\":\"MOTHER\",\"isPrimary\":false}").status()).isEqualTo(409);

		ownerA.post(guardians(a) + "/" + guardian + "/restore", "{}");
		ownerA.post(students(a) + "/" + student + "/archive", "{}");
		assertThat(ownerA.put(path, "{\"relationship\":\"MOTHER\",\"isPrimary\":false}").status()).isEqualTo(409);
	}

	@Test
	@DisplayName("Hai yêu cầu đặt người giám hộ chính khác nhau đồng thời: cuối cùng luôn đúng một người chính (DB giữ ràng buộc)")
	void shouldKeepSinglePrimaryUnderConcurrency() throws Exception {
		String student = ownerA.post(students(a), "{\"fullName\":\"Học viên\"}").json("$.id");
		String one = ownerA.post(guardians(a), "{\"fullName\":\"Một\"}").json("$.id");
		String two = ownerA.post(guardians(a), "{\"fullName\":\"Hai\"}").json("$.id");
		TestHttpClient client1 = loggedIn("chu.a@example.com");
		TestHttpClient client2 = loggedIn("chu.a@example.com");
		String base = students(a) + "/" + student + "/guardians/";

		ExecutorService pool = Executors.newFixedThreadPool(2);
		try {
			for (int round = 0; round < 5; round++) {
				List<Callable<Integer>> calls = List.of(
						() -> client1.put(base + one, "{\"relationship\":\"MOTHER\",\"isPrimary\":true}").status(),
						() -> client2.put(base + two, "{\"relationship\":\"FATHER\",\"isPrimary\":true}").status());
				for (Future<Integer> result : pool.invokeAll(calls)) {
					assertThat(result.get()).isIn(200, 409);
				}
				assertThat(((Number) TestPostgres.scalar("SELECT count(*) FROM \"" + a.schema() + "\".student_guardians WHERE is_primary AND student_id = ?", UUID.fromString(student))).intValue())
						.isLessThanOrEqualTo(1);
			}
		}
		finally {
			pool.shutdownNow();
		}
	}

	@Test
	@DisplayName("DB tự bảo vệ: quan hệ lạ, hai người chính, thu hồi mà vẫn là người chính đều bị CHECK/UNIQUE từ chối khi ghi trực tiếp")
	void shouldEnforceLinkConstraintsInDatabase() throws Exception {
		String student = ownerA.post(students(a), "{\"fullName\":\"Học viên\"}").json("$.id");
		String one = ownerA.post(guardians(a), "{\"fullName\":\"Một\"}").json("$.id");
		String two = ownerA.post(guardians(a), "{\"fullName\":\"Hai\"}").json("$.id");
		String insert = "INSERT INTO \"" + a.schema() + "\".student_guardians (student_id, guardian_id, relationship, is_primary, status, revoked_at) VALUES ('%s', '%s', %s)";

		assertThatSql(String.format(insert, student, one, "'ONG_NOI_LA', false, 'ACTIVE', NULL"));
		assertThatSql(String.format(insert, student, one, "'MOTHER', true, 'REVOKED', now()"));
		assertThatSql(String.format(insert, student, one, "'MOTHER', false, 'REVOKED', NULL"));
		TestPostgres.execute(String.format(insert, student, one, "'MOTHER', true, 'ACTIVE', NULL"));
		assertThatSql(String.format(insert, student, two, "'FATHER', true, 'ACTIVE', NULL"));
		assertThatSql(String.format(insert, UUID.randomUUID(), two, "'FATHER', false, 'ACTIVE', NULL"));
	}

	private static void assertThatSql(String sql) {
		org.assertj.core.api.Assertions.assertThatThrownBy(() -> TestPostgres.execute(sql)).as(sql).isInstanceOf(SQLException.class);
	}

	private void grant(ProvisionedTenant tenant, String email, TenantRole role) {
		UUID userId = userService.createUser(email, null, email, PASSWORD).getId();
		membershipService.grant(tenant.id(), userId, Set.of(role));
	}

	private TestHttpClient loggedIn(String email) throws Exception {
		TestHttpClient client = new TestHttpClient(port);
		client.get("/api/v1/auth/csrf");
		Response login = client.post("/api/v1/auth/login", "{\"identifier\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}");
		assertThat(login.status()).isEqualTo(200);
		return client;
	}

	private static String students(ProvisionedTenant tenant) {
		return "/api/v1/tenants/" + tenant.id() + "/students";
	}

	private static String guardians(ProvisionedTenant tenant) {
		return "/api/v1/tenants/" + tenant.id() + "/guardians";
	}

}
