package com.classos.management;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.SQLException;
import java.time.LocalDate;
import java.time.ZoneId;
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

/** TASK-016: lớp, phân công giáo viên và ghi danh qua HTTP thật (BR-003, tái ghi danh, quyền, cách ly, đồng thời, ràng buộc DB). */
class ClassEnrollmentApiIT extends AbstractTenantIT {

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

	// ---------- Lớp ----------

	@Test
	@DisplayName("Vòng đời lớp: tạo ở DRAFT với chi nhánh mặc định, sửa có khóa lạc quan, chuyển trạng thái đúng bảng chuyển, lưu trữ rồi không sửa được")
	void shouldManageClassLifecycle() throws Exception {
		String defaultBranch = ownerA.get(base(a) + "/branches").json("$[0].id");
		Response created = ownerA.post(classes(a), "{\"name\":\"  Toán 9  \",\"subject\":\"Toán\",\"startsOn\":\"2026-09-01\",\"endsOn\":\"2027-05-31\"}");
		assertThat(created.status()).isEqualTo(201);
		assertThat(created.<String>json("$.name")).isEqualTo("Toán 9");
		assertThat(created.<String>json("$.status")).isEqualTo("DRAFT");
		assertThat(created.<String>json("$.branchId")).isEqualTo(defaultBranch);
		String id = created.json("$.id");
		int version = created.json("$.version");

		Response updated = ownerA.patch(classes(a) + "/" + id, "{\"name\":\"Toán 9A\",\"subject\":\"\",\"startsOn\":null,\"endsOn\":null,\"version\":" + version + "}");
		assertThat(updated.status()).isEqualTo(200);
		assertThat((Object) updated.json("$.subject")).isNull();
		assertThat(ownerA.patch(classes(a) + "/" + id, "{\"name\":\"Cũ\",\"version\":" + version + "}").status()).isEqualTo(409);

		assertThat(ownerA.post(classes(a) + "/" + id + "/status", "{\"target\":\"COMPLETED\"}").status()).isEqualTo(409);
		assertThat(ownerA.post(classes(a) + "/" + id + "/status", "{\"target\":\"ACTIVE\"}").<String>json("$.status")).isEqualTo("ACTIVE");
		assertThat(ownerA.post(classes(a) + "/" + id + "/status", "{\"target\":\"COMPLETED\"}").<String>json("$.status")).isEqualTo("COMPLETED");
		assertThat(ownerA.post(classes(a) + "/" + id + "/status", "{\"target\":\"ACTIVE\"}").<String>json("$.status")).isEqualTo("ACTIVE");
		assertThat(ownerA.post(classes(a) + "/" + id + "/status", "{\"target\":\"DRAFT\"}").status()).isEqualTo(409);
		Response archived = ownerA.post(classes(a) + "/" + id + "/status", "{\"target\":\"ARCHIVED\"}");
		assertThat(archived.<String>json("$.status")).isEqualTo("ARCHIVED");
		assertThat(ownerA.post(classes(a) + "/" + id + "/status", "{\"target\":\"ACTIVE\"}").status()).isEqualTo(409);
		assertThat(ownerA.patch(classes(a) + "/" + id, "{\"name\":\"X\",\"version\":" + archived.<Integer>json("$.version") + "}").status()).isEqualTo(409);
		assertThat(ownerA.post(classes(a) + "/" + id + "/status", "{\"target\":\"KHONG_CO\"}").status()).isEqualTo(400);
	}

	@Test
	@DisplayName("Dữ liệu sai: tên trống, kỳ học ngược, chi nhánh không tồn tại, lọc trạng thái lạ; tìm theo tên và phân trang")
	void shouldValidateAndSearchClasses() throws Exception {
		assertThat(ownerA.post(classes(a), "{\"name\":\"\"}").status()).isEqualTo(400);
		assertThat(ownerA.post(classes(a), "{\"name\":\"A\",\"startsOn\":\"2026-12-01\",\"endsOn\":\"2026-01-01\"}").status()).isEqualTo(400);
		assertThat(ownerA.post(classes(a), "{\"name\":\"A\",\"branchId\":\"" + UUID.randomUUID() + "\"}").status()).isEqualTo(400);
		assertThat(ownerA.get(classes(a) + "?status=LA").status()).isEqualTo(400);
		assertThat(ownerA.get(classes(a) + "/" + UUID.randomUUID()).status()).isEqualTo(404);
		for (String name : List.of("Toán 9", "Toán 10", "Văn 9")) {
			assertThat(ownerA.post(classes(a), "{\"name\":\"" + name + "\"}").status()).isEqualTo(201);
		}
		assertThat(ownerA.get(classes(a) + "?q=toán").<List<String>>json("$.items[*].name")).containsExactly("Toán 10", "Toán 9");
		assertThat(ownerA.get(classes(a) + "?status=ACTIVE").<Integer>json("$.totalItems")).isZero();
		assertThat(ownerA.get(classes(a) + "?size=2&page=1").<List<String>>json("$.items")).hasSize(1);
	}

	@Test
	@DisplayName("Phân công giáo viên: thêm, gỡ giữ lịch sử, phân công lại; chỉ giáo viên đang hoạt động, lớp chưa lưu trữ")
	void shouldAssignTeachers() throws Exception {
		String classId = ownerA.post(classes(a), "{\"name\":\"Lớp\"}").json("$.id");
		String lan = ownerA.post(base(a) + "/teachers", "{\"fullName\":\"Cô Lan\"}").json("$.id");
		String minh = ownerA.post(base(a) + "/teachers", "{\"fullName\":\"Thầy Minh\"}").json("$.id");
		String path = classes(a) + "/" + classId + "/teachers";

		assertThat(ownerA.get(path).<List<Object>>json("$")).isEmpty();
		assertThat(ownerA.put(path + "/" + lan, "{}").<List<String>>json("$[*].fullName")).containsExactly("Cô Lan");
		assertThat(ownerA.put(path + "/" + minh, "{}").<List<String>>json("$[?(@.status=='ACTIVE')].fullName")).containsExactlyInAnyOrder("Cô Lan", "Thầy Minh");
		assertThat(ownerA.put(path + "/" + lan, "{}").status()).isEqualTo(200);

		Response removed = ownerA.post(path + "/" + lan + "/remove", "{}");
		assertThat(removed.<List<String>>json("$[?(@.status=='REMOVED')].fullName")).containsExactly("Cô Lan");
		assertThat(ownerA.post(path + "/" + lan + "/remove", "{}").status()).isEqualTo(404);
		assertThat(ownerA.put(path + "/" + lan, "{}").<List<String>>json("$[?(@.status=='ACTIVE')].fullName")).containsExactlyInAnyOrder("Cô Lan", "Thầy Minh");

		ownerA.post(base(a) + "/teachers/" + minh + "/archive", "{}");
		String lan2 = ownerA.post(base(a) + "/teachers", "{\"fullName\":\"Cô Hoa\"}").json("$.id");
		assertThat(ownerA.put(path + "/" + minh, "{}").status()).isEqualTo(409);
		assertThat(ownerA.put(path + "/" + UUID.randomUUID(), "{}").status()).isEqualTo(404);
		ownerA.post(classes(a) + "/" + classId + "/status", "{\"target\":\"ARCHIVED\"}");
		assertThat(ownerA.put(path + "/" + lan2, "{}").status()).isEqualTo(409);
	}

	// ---------- Ghi danh ----------

	@Test
	@DisplayName("Ghi danh: mặc định hiệu lực từ hôm nay; chặn trùng (BR-003); kết thúc giữ lịch sử; sau khi kết thúc được tái ghi danh; danh sách theo lớp và theo học viên")
	void shouldEnrollEndAndReEnroll() throws Exception {
		String classId = activeClass("Toán 9");
		String studentId = student("Nam");
		String path = classes(a) + "/" + classId + "/enrollments";

		Response enrolled = ownerA.post(path, "{\"studentId\":\"" + studentId + "\"}");
		assertThat(enrolled.status()).isEqualTo(201);
		assertThat(enrolled.<String>json("$.studentName")).isEqualTo("Nam");
		assertThat(enrolled.<String>json("$.status")).isEqualTo("ACTIVE");
		assertThat(LocalDate.parse(enrolled.json("$.effectiveFrom"))).isBetween(today().minusDays(1), today().plusDays(1));
		assertThat((Object) enrolled.json("$.effectiveTo")).isNull();
		String enrollmentId = enrolled.json("$.id");

		Response duplicate = ownerA.post(path, "{\"studentId\":\"" + studentId + "\"}");
		assertThat(duplicate.status()).isEqualTo(409);
		assertThat(duplicate.<String>json("$.code")).isEqualTo("RESOURCE_CONFLICT");

		assertThat(ownerA.post(path + "/" + enrollmentId + "/end", "{\"effectiveTo\":\"1999-01-01\"}").status()).isEqualTo(400);
		Response ended = ownerA.post(path + "/" + enrollmentId + "/end", "{}");
		assertThat(ended.status()).isEqualTo(200);
		assertThat(ended.<String>json("$.status")).isEqualTo("ENDED");
		assertThat((Object) ended.json("$.effectiveTo")).isNotNull();
		assertThat(ownerA.post(path + "/" + enrollmentId + "/end", "{}").status()).isEqualTo(409);
		assertThat(ownerA.post(path + "/" + UUID.randomUUID() + "/end", "{}").status()).isEqualTo(404);

		// AUD-002: ghi danh lại không được giao với lần trước (kể cả cùng ngày kết thúc), nếu không học phí bị tính hai lần.
		Response backdated = ownerA.post(path, "{\"studentId\":\"" + studentId + "\",\"effectiveFrom\":\"2026-01-15\"}");
		assertThat(backdated.status()).isEqualTo(409);
		assertThat(backdated.<String>json("$.detail")).contains("ghi danh lại phải từ");
		assertThat(ownerA.post(path, "{\"studentId\":\"" + studentId + "\",\"effectiveFrom\":\"" + ended.json("$.effectiveTo") + "\"}").status()).isEqualTo(409);
		LocalDate nextDay = LocalDate.parse(ended.json("$.effectiveTo")).plusDays(1);
		assertThat(ownerA.post(path, "{\"studentId\":\"" + studentId + "\",\"effectiveFrom\":\"" + nextDay + "\"}").status()).isEqualTo(201);
		assertThat(ownerA.get(path).<List<String>>json("$[*].status")).containsExactlyInAnyOrder("ACTIVE", "ENDED");
		assertThat(ownerA.get(path + "?status=ACTIVE").<List<String>>json("$[*].studentName")).containsExactly("Nam");
		assertThat(ownerA.get(students(a) + "/" + studentId + "/enrollments").<List<String>>json("$[*].status")).containsExactlyInAnyOrder("ACTIVE", "ENDED");
		assertThat(ownerA.get(students(a) + "/" + UUID.randomUUID() + "/enrollments").status()).isEqualTo(404);
	}

	@Test
	@DisplayName("Nghỉ học (NH1): lưu trữ học viên đóng mọi ghi danh theo ngày đã chọn; khôi phục rồi ghi danh lại từ hôm sau được")
	void shouldCloseEnrollmentsWhenStudentArchived() throws Exception {
		String math = activeClass("Toán");
		String english = activeClass("Anh");
		String studentId = student("Nam");
		for (String classId : List.of(math, english)) {
			assertThat(ownerA.post(classes(a) + "/" + classId + "/enrollments", "{\"studentId\":\"" + studentId + "\",\"effectiveFrom\":\"2026-01-01\"}").status()).isEqualTo(201);
		}
		LocalDate lastDay = today().minusDays(1);

		assertThat(ownerA.post(students(a) + "/" + studentId + "/archive", "{\"effectiveTo\":\"" + lastDay + "\"}").status()).isEqualTo(200);

		Response enrollments = ownerA.get(students(a) + "/" + studentId + "/enrollments");
		assertThat(enrollments.<List<String>>json("$[*].status")).containsExactly("ENDED", "ENDED");
		assertThat(enrollments.<List<String>>json("$[*].effectiveTo")).containsExactly(lastDay.toString(), lastDay.toString());
		assertThat(ownerA.post(students(a) + "/" + studentId + "/restore", "{}").status()).isEqualTo(200);
		assertThat(ownerA.post(classes(a) + "/" + math + "/enrollments", "{\"studentId\":\"" + studentId + "\"}").status()).isEqualTo(201);
	}

	@Test
	@DisplayName("Kết thúc lớp đóng mọi ghi danh còn mở, mặc định ngày cuối là hôm nay")
	void shouldCloseEnrollmentsWhenClassCompleted() throws Exception {
		String classId = activeClass("Toán");
		String path = classes(a) + "/" + classId + "/enrollments";
		ownerA.post(path, "{\"studentId\":\"" + student("An") + "\",\"effectiveFrom\":\"2026-01-01\"}");
		ownerA.post(path, "{\"studentId\":\"" + student("Bình") + "\",\"effectiveFrom\":\"2026-01-01\"}");

		assertThat(ownerA.post(classes(a) + "/" + classId + "/status", "{\"target\":\"COMPLETED\"}").status()).isEqualTo(200);

		Response enrollments = ownerA.get(path);
		assertThat(enrollments.<List<String>>json("$[*].status")).containsExactly("ENDED", "ENDED");
		assertThat(enrollments.<List<String>>json("$[*].effectiveTo")).containsOnly(today().toString());
	}

	@Test
	@DisplayName("Không đóng ghi danh trước buổi đã điểm danh; từ chối thì trạng thái học viên và ghi danh giữ nguyên")
	void shouldRefuseClosingBeforeAttendedSession() throws Exception {
		String classId = activeClass("Toán");
		String studentId = student("Nam");
		String enrollmentId = ownerA.post(classes(a) + "/" + classId + "/enrollments", "{\"studentId\":\"" + studentId + "\",\"effectiveFrom\":\"2026-01-01\"}").json("$.id");
		LocalDate attended = today().minusDays(2);
		String sessions = classes(a) + "/" + classId + "/sessions";
		String sessionId = ownerA.post(sessions, "{\"date\":\"" + attended + "\",\"startTime\":\"18:00\",\"endTime\":\"19:00\"}").json("$.id");
		assertThat(ownerA.put(sessions + "/" + sessionId + "/attendance", "{\"marks\":[{\"enrollmentId\":\"" + enrollmentId + "\",\"status\":\"PRESENT\"}]}").status()).isEqualTo(200);
		String tooEarly = "{\"effectiveTo\":\"" + attended.minusDays(1) + "\"}";

		Response refused = ownerA.post(students(a) + "/" + studentId + "/archive", tooEarly);

		assertThat(refused.status()).isEqualTo(409);
		assertThat(refused.<String>json("$.detail")).contains("Ngày kết thúc phải từ");
		assertThat(ownerA.get(students(a) + "/" + studentId).<String>json("$.status")).isEqualTo("ACTIVE");
		assertThat(ownerA.get(classes(a) + "/" + classId + "/enrollments").<List<String>>json("$[*].status")).containsExactly("ACTIVE");
		assertThat(ownerA.post(classes(a) + "/" + classId + "/status", "{\"target\":\"COMPLETED\",\"effectiveTo\":\"" + attended.minusDays(1) + "\"}").status()).isEqualTo(409);
		assertThat(ownerA.get(classes(a) + "/" + classId).<String>json("$.status")).isEqualTo("ACTIVE");
		assertThat(ownerA.post(students(a) + "/" + studentId + "/archive", "{\"effectiveTo\":\"" + attended + "\"}").status()).isEqualTo(200);
	}

	@Test
	@DisplayName("Không ghi danh vào lớp đã hoàn thành/lưu trữ, học viên đã lưu trữ hoặc không tồn tại; lớp DRAFT thì được")
	void shouldRefuseInvalidEnrollmentTargets() throws Exception {
		String draft = ownerA.post(classes(a), "{\"name\":\"Lớp nháp\"}").json("$.id");
		String active = activeClass("Lớp chạy");
		String studentId = student("Nam");
		String archivedStudent = student("Đã nghỉ");
		ownerA.post(students(a) + "/" + archivedStudent + "/archive", "{}");

		assertThat(ownerA.post(classes(a) + "/" + draft + "/enrollments", "{\"studentId\":\"" + studentId + "\"}").status()).isEqualTo(201);
		assertThat(ownerA.post(classes(a) + "/" + active + "/enrollments", "{\"studentId\":\"" + archivedStudent + "\"}").status()).isEqualTo(409);
		assertThat(ownerA.post(classes(a) + "/" + active + "/enrollments", "{\"studentId\":\"" + UUID.randomUUID() + "\"}").status()).isEqualTo(404);
		assertThat(ownerA.post(classes(a) + "/" + active + "/enrollments", "{}").status()).isEqualTo(400);
		ownerA.post(classes(a) + "/" + active + "/status", "{\"target\":\"COMPLETED\"}");
		assertThat(ownerA.post(classes(a) + "/" + active + "/enrollments", "{\"studentId\":\"" + studentId + "\"}").status()).isEqualTo(409);
		assertThat(ownerA.post(classes(a) + "/" + UUID.randomUUID() + "/enrollments", "{\"studentId\":\"" + studentId + "\"}").status()).isEqualTo(404);
	}

	@Test
	@DisplayName("Hai yêu cầu ghi danh trùng đồng thời: đúng một thành công, DB chỉ có một ghi danh ACTIVE")
	void shouldAllowOnlyOneActiveEnrollmentUnderConcurrency() throws Exception {
		String classId = activeClass("Lớp");
		TestHttpClient client1 = loggedIn("chu.a@example.com");
		TestHttpClient client2 = loggedIn("chu.a@example.com");
		ExecutorService pool = Executors.newFixedThreadPool(2);
		try {
			for (int round = 0; round < 5; round++) {
				String studentId = student("Học viên " + round);
				String body = "{\"studentId\":\"" + studentId + "\"}";
				String path = classes(a) + "/" + classId + "/enrollments";
				List<Callable<Integer>> calls = List.of(() -> client1.post(path, body).status(), () -> client2.post(path, body).status());
				List<Integer> statuses = new java.util.ArrayList<>();
				for (Future<Integer> result : pool.invokeAll(calls)) {
					statuses.add(result.get());
				}
				assertThat(statuses).containsExactlyInAnyOrder(201, 409);
				assertThat(((Number) TestPostgres.scalar("SELECT count(*) FROM \"" + a.schema() + "\".enrollments WHERE status = 'ACTIVE' AND student_id = ?", UUID.fromString(studentId))).intValue()).isEqualTo(1);
			}
		}
		finally {
			pool.shutdownNow();
		}
	}

	// ---------- Quyền và cách ly ----------

	@Test
	@DisplayName("Quyền: kế toán xem lớp nhưng không tạo/ghi danh; giáo viên (phạm vi lớp) chưa thấy lớp nào cho tới khi có lọc theo phân công; quản lý làm được")
	void shouldEnforceRolePermissionsAndDataScope() throws Exception {
		String classId = activeClass("Lớp");
		String studentId = student("Nam");
		grant(a, "kt@example.com", TenantRole.ACCOUNTANT);
		grant(a, "gv@example.com", TenantRole.TEACHER);
		grant(a, "ql@example.com", TenantRole.MANAGER);
		TestHttpClient accountant = loggedIn("kt@example.com");
		TestHttpClient teacher = loggedIn("gv@example.com");
		TestHttpClient manager = loggedIn("ql@example.com");
		String body = "{\"studentId\":\"" + studentId + "\"}";

		assertThat(accountant.get(classes(a) + "/" + classId).status()).isEqualTo(200);
		assertThat(accountant.get(classes(a) + "/" + classId + "/enrollments").status()).isEqualTo(200);
		assertThat(accountant.post(classes(a), "{\"name\":\"X\"}").status()).isEqualTo(403);
		assertThat(accountant.post(classes(a) + "/" + classId + "/enrollments", body).status()).isEqualTo(403);
		assertThat(accountant.put(classes(a) + "/" + classId + "/teachers/" + UUID.randomUUID(), "{}").status()).isEqualTo(403);

		assertThat(teacher.get(classes(a)).<Integer>json("$.totalItems")).isZero();
		assertThat(teacher.get(classes(a) + "/" + classId).status()).isEqualTo(404);
		assertThat(teacher.get(classes(a) + "/" + classId + "/enrollments").status()).isEqualTo(404);
		assertThat(teacher.get(classes(a) + "/" + classId + "/teachers").status()).isEqualTo(404);
		assertThat(teacher.post(classes(a), "{\"name\":\"X\"}").status()).isEqualTo(403);
		assertThat(teacher.post(classes(a) + "/" + classId + "/enrollments", body).status()).isEqualTo(403);

		assertThat(manager.post(classes(a) + "/" + classId + "/enrollments", body).status()).isEqualTo(201);
		assertThat(manager.post(classes(a), "{\"name\":\"Do quản lý\"}").status()).isEqualTo(201);
	}

	@Test
	@DisplayName("Cách ly tenant: không đọc/ghi danh/phân công qua id của tổ chức khác; học viên của B không ghi danh được vào lớp của A")
	void shouldIsolateTenants() throws Exception {
		TestHttpClient ownerB = loggedIn("chu.b@example.com");
		String classA = activeClass("Lớp của A");
		String classB = ownerB.post(classes(b), "{\"name\":\"Lớp của B\"}").json("$.id");
		String studentB = ownerB.post(students(b), "{\"fullName\":\"Học viên của B\"}").json("$.id");
		String teacherB = ownerB.post(base(b) + "/teachers", "{\"fullName\":\"Giáo viên của B\"}").json("$.id");

		assertThat(ownerA.get(classes(b)).status()).isEqualTo(404);
		assertThat(ownerA.get(classes(a) + "/" + classB).status()).isEqualTo(404);
		assertThat(ownerA.post(classes(a) + "/" + classB + "/enrollments", "{\"studentId\":\"" + studentB + "\"}").status()).isEqualTo(404);
		assertThat(ownerA.post(classes(a) + "/" + classA + "/enrollments", "{\"studentId\":\"" + studentB + "\"}").status()).isEqualTo(404);
		assertThat(ownerA.put(classes(a) + "/" + classA + "/teachers/" + teacherB, "{}").status()).isEqualTo(404);
		assertThat(ownerB.get(classes(b) + "/" + classB + "/enrollments").<List<Object>>json("$")).isEmpty();
		// Ghi danh của lớp A không truy cập được bằng đường dẫn của lớp B dù cùng tenant.
		String otherClass = activeClass("Lớp khác");
		String student = student("Nam");
		String enrollmentId = ownerA.post(classes(a) + "/" + classA + "/enrollments", "{\"studentId\":\"" + student + "\"}").json("$.id");
		assertThat(ownerA.post(classes(a) + "/" + otherClass + "/enrollments/" + enrollmentId + "/end", "{}").status()).isEqualTo(404);
	}

	// ---------- Ràng buộc DB ----------

	@Test
	@DisplayName("DB tự bảo vệ: trùng ghi danh ACTIVE, ghi danh kết thúc không có ngày, ngày kết thúc trước ngày bắt đầu, lớp với chi nhánh không tồn tại, trạng thái lạ")
	void shouldEnforceConstraintsInDatabase() throws Exception {
		String classId = activeClass("Lớp");
		String studentId = student("Nam");
		String schema = "\"" + a.schema() + "\"";
		String enrollments = "INSERT INTO " + schema + ".enrollments (student_id, class_id, effective_from, effective_to, status) VALUES ('" + studentId + "', '" + classId + "', %s)";

		TestPostgres.execute(String.format(enrollments, "'2026-01-01', NULL, 'ACTIVE'"));
		assertSqlRejected(String.format(enrollments, "'2026-02-01', NULL, 'ACTIVE'"));
		assertSqlRejected(String.format(enrollments, "'2026-02-01', NULL, 'ENDED'"));
		assertSqlRejected(String.format(enrollments, "'2026-02-01', '2026-01-01', 'ENDED'"));
		assertSqlRejected(String.format(enrollments, "'2026-02-01', '2026-03-01', 'ACTIVE'"));
		assertSqlRejected(String.format(enrollments, "'2026-02-01', '2026-03-01', 'KHAC'"));
		// V014: ghi danh đã kết thúc cũng không được giao khoảng với ghi danh khác của cùng học viên và lớp.
		assertSqlRejected(String.format(enrollments, "'2025-12-01', '2026-01-01', 'ENDED'"));
		TestPostgres.execute(String.format(enrollments, "'2025-11-01', '2025-12-31', 'ENDED'"));
		assertSqlRejected("INSERT INTO " + schema + ".classes (branch_id, name) VALUES ('" + UUID.randomUUID() + "', 'Lớp ma')");
		assertSqlRejected("INSERT INTO " + schema + ".classes (branch_id, name, status) SELECT id, 'Lớp lạ', 'MOI' FROM " + schema + ".branches");
		assertThat(((Number) TestPostgres.scalar("SELECT count(*) FROM pg_constraint WHERE conname = 'uq_enrollments_id_class' AND connamespace = ?::regnamespace", schema)).intValue()).isEqualTo(1);
	}

	private static void assertSqlRejected(String sql) {
		assertThatThrownBy(() -> TestPostgres.execute(sql)).as(sql).isInstanceOf(SQLException.class);
	}

	private String activeClass(String name) throws Exception {
		String id = ownerA.post(classes(a), "{\"name\":\"" + name + "\"}").json("$.id");
		assertThat(ownerA.post(classes(a) + "/" + id + "/status", "{\"target\":\"ACTIVE\"}").status()).isEqualTo(200);
		return id;
	}

	private String student(String name) throws Exception {
		return ownerA.post(students(a), "{\"fullName\":\"" + name + "\"}").json("$.id");
	}

	private static LocalDate today() {
		return LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));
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

	private static String base(ProvisionedTenant tenant) {
		return "/api/v1/tenants/" + tenant.id();
	}

	private static String classes(ProvisionedTenant tenant) {
		return base(tenant) + "/classes";
	}

	private static String students(ProvisionedTenant tenant) {
		return base(tenant) + "/students";
	}

}
