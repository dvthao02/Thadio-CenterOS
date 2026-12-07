package com.classos.management;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Set;
import java.util.UUID;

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

/** TASK-016A: quản lý nhân sự (thành viên + liên kết giáo viên) và phạm vi dữ liệu theo lớp được phân công của TEACHER. */
class StaffAndTeacherScopeApiIT extends AbstractTenantIT {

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

	// ---------- Nhân sự ----------

	@Test
	@DisplayName("OWNER thêm tài khoản có sẵn làm giáo viên và gắn hồ sơ; danh sách hiện liên kết; người đó đăng nhập vào được tổ chức")
	void shouldAddTeacherMemberAndLinkProfile() throws Exception {
		newUser("gv@example.com", "Cô Lan");
		String teacherId = ownerA.post(base(a) + "/teachers", "{\"fullName\":\"Cô Lan (hồ sơ)\"}").json("$.id");

		Response added = ownerA.post(members(a), "{\"identifier\":\"GV@Example.com\",\"roles\":[\"TEACHER\"],\"teacherId\":\"" + teacherId + "\"}");
		assertThat(added.status()).isEqualTo(201);
		assertThat(added.<String>json("$.status")).isEqualTo("ACTIVE");
		assertThat(added.<List<String>>json("$.roles")).containsExactly("TEACHER");
		assertThat(added.<String>json("$.teacherId")).isEqualTo(teacherId);
		assertThat(added.<String>json("$.teacherName")).isEqualTo("Cô Lan (hồ sơ)");

		assertThat(ownerA.get(members(a)).<List<String>>json("$[*].email")).containsExactlyInAnyOrder("chu.a@example.com", "gv@example.com");
		assertThat(loggedIn("gv@example.com").get(base(a) + "/branches").status()).isEqualTo(200);
		assertThat(ownerA.post(members(a), "{\"identifier\":\"gv@example.com\",\"roles\":[\"MANAGER\"]}").status()).isEqualTo(409);
	}

	@Test
	@DisplayName("OWNER tạo luôn tài khoản cho nhân sự mới bằng mật khẩu khởi tạo: đăng nhập được, gắn hồ sơ giáo viên; mật khẩu yếu 400; hồ sơ đã gắn 409 và không để lại tài khoản mồ côi")
	void shouldCreateAccountWhenAddingMember() throws Exception {
		String teacherId = ownerA.post(base(a) + "/teachers", "{\"fullName\":\"Thầy Minh\"}").json("$.id");

		assertThat(ownerA.post(members(a), "{\"identifier\":\"thay.minh@example.com\",\"roles\":[\"TEACHER\"],\"initialPassword\":\"ngan\"}").status()).isEqualTo(400);
		assertThat(TestPostgres.scalar("SELECT count(*) FROM platform.users WHERE email = 'thay.minh@example.com'")).isEqualTo(0L);

		Response added = ownerA.post(members(a), "{\"identifier\":\"Thay.Minh@Example.com\",\"roles\":[\"TEACHER\"],\"teacherId\":\"" + teacherId
				+ "\",\"displayName\":\"Thầy Minh\",\"initialPassword\":\"" + PASSWORD + "\"}");
		assertThat(added.status()).isEqualTo(201);
		assertThat(added.<String>json("$.email")).isEqualTo("thay.minh@example.com");
		assertThat(added.<String>json("$.displayName")).isEqualTo("Thầy Minh");
		assertThat(added.<String>json("$.teacherId")).isEqualTo(teacherId);
		assertThat(added.body()).doesNotContain(PASSWORD);
		assertThat(loggedIn("thay.minh@example.com").get(base(a) + "/branches").status()).isEqualTo(200);

		// Hồ sơ đã gắn tài khoản khác: từ chối TRƯỚC khi tạo tài khoản mới.
		assertThat(ownerA.post(members(a), "{\"identifier\":\"khac@example.com\",\"roles\":[\"TEACHER\"],\"teacherId\":\"" + teacherId
				+ "\",\"initialPassword\":\"" + PASSWORD + "\"}").status()).isEqualTo(409);
		assertThat(TestPostgres.scalar("SELECT count(*) FROM platform.users WHERE email = 'khac@example.com'")).isEqualTo(0L);

		// Tài khoản đã có thì initialPassword bị bỏ qua (không đổi mật khẩu người khác).
		newUser("co.san@example.com", "Có sẵn");
		assertThat(ownerA.post(members(a), "{\"identifier\":\"co.san@example.com\",\"roles\":[\"ACCOUNTANT\"],\"initialPassword\":\"mat-khau-moi-999\"}").status()).isEqualTo(201);
		assertThat(loggedIn("co.san@example.com").get(base(a) + "/branches").status()).isEqualTo(200);
	}

	@Test
	@DisplayName("Dữ liệu sai: tài khoản không tồn tại 404, role GUARDIAN/trống 400, teacherId mà không có role TEACHER 400, hồ sơ giáo viên của tổ chức khác 404")
	void shouldValidateAddMember() throws Exception {
		newUser("nv@example.com", "Nhân viên");
		String teacherOfB = loggedIn("chu.b@example.com").post(base(b) + "/teachers", "{\"fullName\":\"GV của B\"}").json("$.id");
		String teacherA = ownerA.post(base(a) + "/teachers", "{\"fullName\":\"GV A\"}").json("$.id");

		assertThat(ownerA.post(members(a), "{\"identifier\":\"khong.co@example.com\",\"roles\":[\"MANAGER\"]}").status()).isEqualTo(404);
		assertThat(ownerA.post(members(a), "{\"identifier\":\"nv@example.com\",\"roles\":[\"GUARDIAN\"]}").status()).isEqualTo(400);
		assertThat(ownerA.post(members(a), "{\"identifier\":\"nv@example.com\",\"roles\":[]}").status()).isEqualTo(400);
		assertThat(ownerA.post(members(a), "{\"identifier\":\"\",\"roles\":[\"MANAGER\"]}").status()).isEqualTo(400);
		assertThat(ownerA.post(members(a), "{\"identifier\":\"nv@example.com\",\"roles\":[\"MANAGER\"],\"teacherId\":\"" + teacherA + "\"}").status()).isEqualTo(400);
		assertThat(ownerA.post(members(a), "{\"identifier\":\"nv@example.com\",\"roles\":[\"TEACHER\"],\"teacherId\":\"" + teacherOfB + "\"}").status()).isEqualTo(404);
		// Mọi lần thất bại ở trên không để lại membership.
		assertThat(ownerA.get(members(a)).<List<String>>json("$[*].email")).containsExactly("chu.a@example.com");
	}

	@Test
	@DisplayName("Xung đột liên kết: hồ sơ đã gắn tài khoản khác, tài khoản đã gắn hồ sơ khác, hồ sơ lưu trữ đều 409 và không để lại membership")
	void shouldRejectConflictingLinks() throws Exception {
		newUser("gv1@example.com", "GV 1");
		newUser("gv2@example.com", "GV 2");
		String t1 = ownerA.post(base(a) + "/teachers", "{\"fullName\":\"Hồ sơ 1\"}").json("$.id");
		String t2 = ownerA.post(base(a) + "/teachers", "{\"fullName\":\"Hồ sơ 2\"}").json("$.id");
		String archived = ownerA.post(base(a) + "/teachers", "{\"fullName\":\"Hồ sơ cũ\"}").json("$.id");
		ownerA.post(base(a) + "/teachers/" + archived + "/archive", "{}");

		assertThat(ownerA.post(members(a), "{\"identifier\":\"gv1@example.com\",\"roles\":[\"TEACHER\"],\"teacherId\":\"" + t1 + "\"}").status()).isEqualTo(201);
		assertThat(ownerA.post(members(a), "{\"identifier\":\"gv2@example.com\",\"roles\":[\"TEACHER\"],\"teacherId\":\"" + t1 + "\"}").status()).isEqualTo(409);
		assertThat(ownerA.post(members(a), "{\"identifier\":\"gv2@example.com\",\"roles\":[\"TEACHER\"],\"teacherId\":\"" + archived + "\"}").status()).isEqualTo(409);
		assertThat(ownerA.get(members(a)).<List<String>>json("$[*].email")).containsExactlyInAnyOrder("chu.a@example.com", "gv1@example.com");

		String gv2 = ownerA.post(members(a), "{\"identifier\":\"gv2@example.com\",\"roles\":[\"TEACHER\"]}").json("$.userId");
		assertThat(ownerA.put(members(a) + "/" + gv2 + "/teacher", "{\"teacherId\":\"" + t1 + "\"}").status()).isEqualTo(409);
		String gv1 = ownerA.get(members(a)).<List<String>>json("$[?(@.email=='gv1@example.com')].userId").get(0);
		assertThat(ownerA.put(members(a) + "/" + gv1 + "/teacher", "{\"teacherId\":\"" + t2 + "\"}").status()).isEqualTo(409);

		assertThat(ownerA.put(members(a) + "/" + gv2 + "/teacher", "{\"teacherId\":\"" + t2 + "\"}").<String>json("$.teacherId")).isEqualTo(t2);
		assertThat((Object) ownerA.put(members(a) + "/" + gv2 + "/teacher", "{}").json("$.teacherId")).isNull();
		assertThat(ownerA.put(members(a) + "/" + gv2 + "/teacher", "{\"teacherId\":\"" + t1 + "\"}").status()).isEqualTo(409);
	}

	@Test
	@DisplayName("Đổi role, thu hồi: không bỏ được OWNER cuối cùng; người bị thu hồi mất truy cập; thêm lại được")
	void shouldChangeRolesAndRevoke() throws Exception {
		newUser("nv@example.com", "Nhân viên");
		String owner = ownerA.get(members(a)).<String>json("$[0].userId");
		String nv = ownerA.post(members(a), "{\"identifier\":\"nv@example.com\",\"roles\":[\"ACCOUNTANT\"]}").json("$.userId");
		TestHttpClient staff = loggedIn("nv@example.com");
		assertThat(staff.get(base(a) + "/students").status()).isEqualTo(200);

		Response changed = ownerA.put(members(a) + "/" + nv + "/roles", "{\"roles\":[\"MANAGER\",\"ACCOUNTANT\"]}");
		assertThat(changed.<List<String>>json("$.roles")).containsExactlyInAnyOrder("MANAGER", "ACCOUNTANT");
		assertThat(ownerA.put(members(a) + "/" + nv + "/roles", "{\"roles\":[\"GUARDIAN\"]}").status()).isEqualTo(400);
		assertThat(ownerA.put(members(a) + "/" + UUID.randomUUID() + "/roles", "{\"roles\":[\"MANAGER\"]}").status()).isEqualTo(404);

		Response demote = ownerA.put(members(a) + "/" + owner + "/roles", "{\"roles\":[\"MANAGER\"]}");
		assertThat(demote.status()).isEqualTo(409);
		assertThat(demote.<String>json("$.code")).isEqualTo("LAST_OWNER_REQUIRED");
		assertThat(ownerA.post(members(a) + "/" + owner + "/revoke", "{}").<String>json("$.code")).isEqualTo("LAST_OWNER_REQUIRED");

		Response revoked = ownerA.post(members(a) + "/" + nv + "/revoke", "{}");
		assertThat(revoked.<String>json("$.status")).isEqualTo("REVOKED");
		assertThat(staff.get(base(a) + "/students").status()).isEqualTo(404);
		assertThat(ownerA.put(members(a) + "/" + nv + "/teacher", "{}").status()).isEqualTo(404);
		assertThat(ownerA.post(members(a), "{\"identifier\":\"nv@example.com\",\"roles\":[\"MANAGER\"]}").<String>json("$.status")).isEqualTo("ACTIVE");
	}

	@Test
	@DisplayName("Quyền và cách ly: chỉ OWNER quản lý nhân sự; không đăng nhập 401; tổ chức khác 404; không đổi/thu hồi được thành viên tổ chức khác")
	void shouldProtectStaffApi() throws Exception {
		grant(a, "ql@example.com", TenantRole.MANAGER);
		grant(a, "kt@example.com", TenantRole.ACCOUNTANT);
		grant(a, "gv@example.com", TenantRole.TEACHER);
		for (String email : List.of("ql@example.com", "kt@example.com", "gv@example.com")) {
			TestHttpClient client = loggedIn(email);
			assertThat(client.get(members(a)).status()).isEqualTo(403);
			assertThat(client.post(members(a), "{\"identifier\":\"chu.a@example.com\",\"roles\":[\"OWNER\"]}").status()).isEqualTo(403);
			assertThat(client.post(members(a) + "/" + UUID.randomUUID() + "/revoke", "{}").status()).isEqualTo(403);
		}
		assertThat(new TestHttpClient(port).get(members(a)).status()).isEqualTo(401);

		TestHttpClient ownerB = loggedIn("chu.b@example.com");
		String ownerAUser = ownerA.get(members(a)).<String>json("$[0].userId");
		assertThat(ownerB.get(members(a)).status()).isEqualTo(404);
		assertThat(ownerB.post(members(b) + "/" + ownerAUser + "/revoke", "{}").status()).isEqualTo(404);
		assertThat(ownerB.put(members(b) + "/" + ownerAUser + "/roles", "{\"roles\":[\"MANAGER\"]}").status()).isEqualTo(404);
		assertThat(ownerA.get(members(a)).<List<String>>json("$[*].email")).contains("chu.a@example.com");
	}

	// ---------- Phạm vi dữ liệu của TEACHER ----------

	@Test
	@DisplayName("TEACHER chỉ thấy lớp được phân công, học viên đang học trong các lớp đó và ghi danh của chúng; lớp/học viên khác 404")
	void shouldScopeTeacherToAssignedClasses() throws Exception {
		newUser("gv@example.com", "Cô Lan");
		String lan = ownerA.post(base(a) + "/teachers", "{\"fullName\":\"Cô Lan\"}").json("$.id");
		ownerA.post(members(a), "{\"identifier\":\"gv@example.com\",\"roles\":[\"TEACHER\"],\"teacherId\":\"" + lan + "\"}");
		String mine = activeClass("Lớp của cô Lan");
		String other = activeClass("Lớp của người khác");
		String unassignedHistory = activeClass("Lớp đã gỡ");
		assertThat(ownerA.put(classes(a) + "/" + mine + "/teachers/" + lan, "{}").status()).isEqualTo(200);
		ownerA.put(classes(a) + "/" + unassignedHistory + "/teachers/" + lan, "{}");
		ownerA.post(classes(a) + "/" + unassignedHistory + "/teachers/" + lan + "/remove", "{}");

		String inMine = student("Học viên lớp mình");
		String inBoth = student("Học viên cả hai lớp");
		String inOther = student("Học viên lớp khác");
		String nobody = student("Chưa xếp lớp");
		enroll(mine, inMine);
		enroll(mine, inBoth);
		enroll(other, inBoth);
		enroll(other, inOther);
		enroll(unassignedHistory, nobody);

		TestHttpClient teacher = loggedIn("gv@example.com");
		assertThat(teacher.get(classes(a)).<List<String>>json("$.items[*].name")).containsExactly("Lớp của cô Lan");
		assertThat(teacher.get(classes(a)).<Integer>json("$.totalItems")).isEqualTo(1);
		assertThat(teacher.get(classes(a) + "/" + mine).status()).isEqualTo(200);
		for (String hidden : List.of(other, unassignedHistory)) {
			assertThat(teacher.get(classes(a) + "/" + hidden).status()).isEqualTo(404);
			assertThat(teacher.get(classes(a) + "/" + hidden + "/enrollments").status()).isEqualTo(404);
			assertThat(teacher.get(classes(a) + "/" + hidden + "/teachers").status()).isEqualTo(404);
		}
		assertThat(teacher.get(classes(a) + "/" + mine + "/enrollments").<List<String>>json("$[*].studentName"))
				.containsExactlyInAnyOrder("Học viên lớp mình", "Học viên cả hai lớp");
		assertThat(teacher.get(classes(a) + "/" + mine + "/teachers").<List<String>>json("$[*].fullName")).containsExactly("Cô Lan");

		assertThat(teacher.get(students(a)).<List<String>>json("$.items[*].fullName")).containsExactly("Học viên cả hai lớp", "Học viên lớp mình");
		assertThat(teacher.get(students(a) + "?q=cả").<Integer>json("$.totalItems")).isEqualTo(1);
		assertThat(teacher.get(students(a) + "/" + inMine).status()).isEqualTo(200);
		assertThat(teacher.get(students(a) + "/" + inOther).status()).isEqualTo(404);
		assertThat(teacher.get(students(a) + "/" + nobody).status()).isEqualTo(404);

		// Ghi danh của học viên chỉ lộ phần thuộc lớp mình dạy.
		assertThat(teacher.get(students(a) + "/" + inBoth + "/enrollments").<List<String>>json("$[*].classId")).containsExactly(mine);
		assertThat(ownerA.get(students(a) + "/" + inBoth + "/enrollments").<List<Object>>json("$")).hasSize(2);
		assertThat(teacher.get(students(a) + "/" + inOther + "/enrollments").status()).isEqualTo(404);

		// Không có quyền ghi.
		assertThat(teacher.post(classes(a) + "/" + mine + "/enrollments", "{\"studentId\":\"" + nobody + "\"}").status()).isEqualTo(403);
		assertThat(teacher.patch(students(a) + "/" + inMine, "{\"fullName\":\"X\",\"version\":0}").status()).isEqualTo(403);
		assertThat(teacher.get(base(a) + "/guardians").status()).isEqualTo(403);
		assertThat(teacher.get(students(a) + "/" + inMine + "/guardians").status()).isEqualTo(403);
	}

	@Test
	@DisplayName("Phạm vi cập nhật theo thời gian thực: kết thúc ghi danh, gỡ phân công, lưu trữ hồ sơ giáo viên hoặc gỡ liên kết thì mất quyền xem ngay")
	void shouldDropScopeImmediately() throws Exception {
		newUser("gv@example.com", "Cô Lan");
		String lan = ownerA.post(base(a) + "/teachers", "{\"fullName\":\"Cô Lan\"}").json("$.id");
		String userId = ownerA.post(members(a), "{\"identifier\":\"gv@example.com\",\"roles\":[\"TEACHER\"],\"teacherId\":\"" + lan + "\"}").json("$.userId");
		String classId = activeClass("Lớp");
		String studentId = student("Nam");
		ownerA.put(classes(a) + "/" + classId + "/teachers/" + lan, "{}");
		String enrollmentId = enroll(classId, studentId);
		TestHttpClient teacher = loggedIn("gv@example.com");

		assertThat(teacher.get(students(a) + "/" + studentId).status()).isEqualTo(200);
		ownerA.post(classes(a) + "/" + classId + "/enrollments/" + enrollmentId + "/end", "{}");
		assertThat(teacher.get(students(a) + "/" + studentId).status()).isEqualTo(404);
		assertThat(teacher.get(classes(a) + "/" + classId).status()).isEqualTo(200);

		ownerA.post(classes(a) + "/" + classId + "/teachers/" + lan + "/remove", "{}");
		assertThat(teacher.get(classes(a) + "/" + classId).status()).isEqualTo(404);
		ownerA.put(classes(a) + "/" + classId + "/teachers/" + lan, "{}");
		assertThat(teacher.get(classes(a) + "/" + classId).status()).isEqualTo(200);

		ownerA.post(base(a) + "/teachers/" + lan + "/archive", "{}");
		assertThat(teacher.get(classes(a)).<Integer>json("$.totalItems")).isZero();
		ownerA.post(base(a) + "/teachers/" + lan + "/restore", "{}");
		assertThat(teacher.get(classes(a)).<Integer>json("$.totalItems")).isEqualTo(1);

		ownerA.put(members(a) + "/" + userId + "/teacher", "{}");
		assertThat(teacher.get(classes(a)).<Integer>json("$.totalItems")).isZero();
		assertThat(teacher.get(classes(a) + "/" + classId).status()).isEqualTo(404);
	}

	@Test
	@DisplayName("Hai giáo viên cùng tổ chức không thấy dữ liệu của nhau; giáo viên cùng tên ở tổ chức khác không ảnh hưởng")
	void shouldKeepTeachersSeparate() throws Exception {
		newUser("gv1@example.com", "GV 1");
		newUser("gv2@example.com", "GV 2");
		String t1 = ownerA.post(base(a) + "/teachers", "{\"fullName\":\"GV 1\"}").json("$.id");
		String t2 = ownerA.post(base(a) + "/teachers", "{\"fullName\":\"GV 2\"}").json("$.id");
		ownerA.post(members(a), "{\"identifier\":\"gv1@example.com\",\"roles\":[\"TEACHER\"],\"teacherId\":\"" + t1 + "\"}");
		ownerA.post(members(a), "{\"identifier\":\"gv2@example.com\",\"roles\":[\"TEACHER\"],\"teacherId\":\"" + t2 + "\"}");
		String class1 = activeClass("Lớp 1");
		String class2 = activeClass("Lớp 2");
		ownerA.put(classes(a) + "/" + class1 + "/teachers/" + t1, "{}");
		ownerA.put(classes(a) + "/" + class2 + "/teachers/" + t2, "{}");
		String s1 = student("HV 1");
		enroll(class1, s1);

		TestHttpClient gv1 = loggedIn("gv1@example.com");
		TestHttpClient gv2 = loggedIn("gv2@example.com");
		assertThat(gv1.get(classes(a)).<List<String>>json("$.items[*].name")).containsExactly("Lớp 1");
		assertThat(gv2.get(classes(a)).<List<String>>json("$.items[*].name")).containsExactly("Lớp 2");
		assertThat(gv1.get(students(a) + "/" + s1).status()).isEqualTo(200);
		assertThat(gv2.get(students(a) + "/" + s1).status()).isEqualTo(404);
		assertThat(gv2.get(classes(a) + "/" + class1 + "/enrollments").status()).isEqualTo(404);

		// Cùng một tài khoản là giáo viên ở tổ chức B (không phân công) thì không thấy gì ở B và không lộ lớp của A.
		grant(b, "gv1@example.com", TenantRole.TEACHER);
		assertThat(gv1.get(classes(b)).<Integer>json("$.totalItems")).isZero();
		assertThat(gv1.get(classes(a)).<Integer>json("$.totalItems")).isEqualTo(1);
	}

	// ---------- Hỗ trợ ----------

	private String activeClass(String name) throws Exception {
		String id = ownerA.post(classes(a), "{\"name\":\"" + name + "\"}").json("$.id");
		assertThat(ownerA.post(classes(a) + "/" + id + "/status", "{\"target\":\"ACTIVE\"}").status()).isEqualTo(200);
		return id;
	}

	private String student(String name) throws Exception {
		return ownerA.post(students(a), "{\"fullName\":\"" + name + "\"}").json("$.id");
	}

	private String enroll(String classId, String studentId) throws Exception {
		Response response = ownerA.post(classes(a) + "/" + classId + "/enrollments", "{\"studentId\":\"" + studentId + "\"}");
		assertThat(response.status()).isEqualTo(201);
		return response.json("$.id");
	}

	private UUID newUser(String email, String name) {
		return userService.createUser(email, null, name, PASSWORD).getId();
	}

	private void grant(ProvisionedTenant tenant, String email, TenantRole role) {
		UUID userId = userService.findActiveByIdentifier(email).map(user -> user.getId()).orElseGet(() -> newUser(email, email));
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

	private static String members(ProvisionedTenant tenant) {
		return base(tenant) + "/members";
	}

	private static String classes(ProvisionedTenant tenant) {
		return base(tenant) + "/classes";
	}

	private static String students(ProvisionedTenant tenant) {
		return base(tenant) + "/students";
	}

}
