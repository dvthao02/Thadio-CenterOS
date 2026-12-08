package com.classos.management;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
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

/** Danh sách lớp và học viên kèm số liệu gộp: đúng con số, và mỗi vai chỉ thấy phần mình được phép. */
class OverviewApiIT extends AbstractTenantIT {

	private static final String PASSWORD = "mat-khau-dung-123";
	private static final LocalDate TODAY = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));
	private static final YearMonth PERIOD = YearMonth.from(TODAY).minusMonths(1);

	@Value("${local.server.port}")
	private int port;

	@Autowired
	private UserService userService;

	@Autowired
	private MembershipService membershipService;

	private ProvisionedTenant a;
	private ProvisionedTenant b;
	private TestHttpClient owner;

	private String math;
	private String english;
	private String an;
	private String binh;
	private String teacherProfile;
	private String missed;
	private String upcoming;

	@BeforeEach
	void setUp() throws Exception {
		TestPostgres.clearIdentity();
		TestPostgres.clearTenants();
		a = provisionTenant("to-chuc-a", "chu.a@example.com");
		b = provisionTenant("to-chuc-b", "chu.b@example.com");
		owner = loggedIn("chu.a@example.com");

		math = activeClass("Toán 6");
		english = activeClass("Anh văn");
		an = student("{\"fullName\":\"An\",\"phone\":\"0901000001\"}");
		binh = student("{\"fullName\":\"Bình\"}");
		String anInMath = enroll(math, an);
		enroll(math, binh);

		teacherProfile = owner.post(base(a) + "/teachers", "{\"fullName\":\"Cô Lan\"}").json("$.id");
		assertThat(owner.put(base(a) + "/classes/" + math + "/teachers/" + teacherProfile, "{}").status()).isEqualTo(200);

		String father = owner.post(base(a) + "/guardians", "{\"fullName\":\"Ba của An\",\"phone\":\"0902000002\"}").json("$.id");
		String mother = owner.post(base(a) + "/guardians", "{\"fullName\":\"Mẹ của An\",\"phone\":\"0903000003\"}").json("$.id");
		owner.put(base(a) + "/students/" + an + "/guardians/" + father, "{\"relationship\":\"FATHER\",\"isPrimary\":false}");
		owner.put(base(a) + "/students/" + an + "/guardians/" + mother, "{\"relationship\":\"MOTHER\",\"isPrimary\":true}");

		String policy = owner.post(base(a) + "/fee-policies", "{\"name\":\"Theo buổi\",\"type\":\"PER_SESSION\",\"amount\":\"150000\"}").json("$.id");
		assertThat(owner.post(base(a) + "/classes/" + math + "/enrollments/" + anInMath + "/fee-policies",
				"{\"feePolicyId\":\"" + policy + "\",\"effectiveFrom\":\"" + PERIOD.atDay(1) + "\"}").status()).isEqualTo(201);
		String taught = session(math, PERIOD.atDay(5));
		String sheet = base(a) + "/classes/" + math + "/sessions/" + taught;
		assertThat(owner.put(sheet + "/attendance", "{\"marks\":[{\"enrollmentId\":\"" + anInMath + "\",\"status\":\"PRESENT\"},{\"enrollmentId\":\""
				+ enrollmentIdOf(math, binh) + "\",\"status\":\"PRESENT\"}]}").status()).isEqualTo(200);
		assertThat(owner.post(sheet + "/complete", "{}").status()).isEqualTo(200);
		Response draft = owner.post(base(a) + "/invoices/drafts", "{\"studentId\":\"" + an + "\",\"period\":\"" + PERIOD + "\"}");
		assertThat(owner.post(base(a) + "/invoices/" + draft.json("$.id") + "/issue", "{\"version\":" + draft.<Integer>json("$.version") + "}").status())
				.isEqualTo(200);
		assertThat(owner.postWithHeader(base(a) + "/payments", "{\"studentId\":\"" + an + "\",\"amount\":\"50000\",\"method\":\"CASH\"}",
				"Idempotency-Key", "overview-key-1").status()).isEqualTo(201);
		// Ghi danh lớp thứ hai sau khi phát hành: lớp chưa gán học phí sẽ khiến hóa đơn bị cảnh báo và không phát hành được.
		enroll(english, an);

		missed = session(math, TODAY.minusDays(2));
		session(math, TODAY.minusDays(1));
		upcoming = session(math, TODAY.plusDays(1));
		session(math, TODAY.plusDays(3));
	}

	@Test
	@DisplayName("Lớp: sĩ số, giáo viên, buổi sắp tới và buổi quá ngày chưa chốt")
	void shouldSummariseClasses() throws Exception {
		Response all = owner.get(base(a) + "/classes/overview");

		assertThat(all.status()).isEqualTo(200);
		assertThat(all.<List<String>>json("$.items[*].name")).containsExactly("Anh văn", "Toán 6");
		assertThat(all.<List<Integer>>json("$.items[*].studentCount")).containsExactly(1, 2);
		assertThat(all.<List<String>>json("$.items[1].teacherNames")).containsExactly("Cô Lan");
		assertThat(all.<String>json("$.items[1].nextSession.id")).isEqualTo(upcoming);
		assertThat(all.<String>json("$.items[1].nextSession.date")).isEqualTo(TODAY.plusDays(1).toString());
		assertThat(all.<Integer>json("$.items[1].pendingSessionCount")).isEqualTo(2);
		assertThat(all.<String>json("$.items[1].oldestPendingSession.id")).isEqualTo(missed);
		assertThat(all.<Object>json("$.items[0].nextSession")).isNull();
		assertThat(all.<Integer>json("$.items[0].pendingSessionCount")).isZero();

		assertThat(owner.get(base(a) + "/classes/overview?q=to").<List<String>>json("$.items[*].name")).containsExactly("Toán 6");
		assertThat(owner.get(base(a) + "/classes/overview?status=DRAFT").<Integer>json("$.totalItems")).isZero();
		assertThat(owner.get(base(a) + "/classes/overview?status=KHAC").status()).isEqualTo(400);
		assertThat(owner.get(base(a) + "/classes/overview?size=101").status()).isEqualTo(400);
		assertThat(owner.get(base(b) + "/classes/overview").status()).isEqualTo(404);
	}

	@Test
	@DisplayName("Học viên: lớp đang học, người giám hộ chính, còn phải thu; lọc theo lớp, còn nợ và tìm theo số điện thoại phụ huynh")
	void shouldSummariseStudents() throws Exception {
		Response all = owner.get(base(a) + "/students/overview");

		assertThat(all.status()).isEqualTo(200);
		assertThat(all.<List<String>>json("$.items[*].fullName")).containsExactly("An", "Bình");
		assertThat(all.<List<String>>json("$.items[0].classes[*].name")).containsExactly("Anh văn", "Toán 6");
		assertThat(all.<String>json("$.items[0].guardian.fullName")).isEqualTo("Mẹ của An");
		assertThat(all.<String>json("$.items[0].guardian.phone")).isEqualTo("0903000003");
		assertThat(all.<String>json("$.items[0].outstandingAmount")).isEqualTo("100000");
		assertThat(all.<Object>json("$.items[1].guardian")).isNull();
		assertThat(all.<String>json("$.items[1].outstandingAmount")).isEqualTo("0");

		assertThat(names("?classId=" + english)).containsExactly("An");
		assertThat(names("?hasDebt=true")).containsExactly("An");
		assertThat(names("?q=0902000002")).containsExactly("An");
		assertThat(names("?q=0901000001")).containsExactly("An");
		assertThat(owner.get(base(a) + "/students/overview?size=1&page=1").<Integer>json("$.totalItems")).isEqualTo(2);
		assertThat(owner.get(base(b) + "/students/overview").status()).isEqualTo(404);
	}

	@Test
	@DisplayName("Giáo viên chỉ thấy lớp được phân công, không thấy công nợ hay số phụ huynh; kế toán thấy công nợ, không thấy phụ huynh")
	void shouldHideWhatARoleMayNotSee() throws Exception {
		UUID teacherUser = grant("gv@example.com", TenantRole.TEACHER);
		assertThat(owner.put(base(a) + "/members/" + teacherUser + "/teacher", "{\"teacherId\":\"" + teacherProfile + "\"}").status()).isEqualTo(200);
		TestHttpClient teacher = loggedIn("gv@example.com");

		Response classes = teacher.get(base(a) + "/classes/overview");
		assertThat(classes.<List<String>>json("$.items[*].name")).containsExactly("Toán 6");
		assertThat(classes.<Object>json("$.items[0].teacherNames")).isNull();
		Response students = teacher.get(base(a) + "/students/overview");
		assertThat(students.<List<String>>json("$.items[*].fullName")).containsExactly("An", "Bình");
		assertThat(students.<List<String>>json("$.items[0].classes[*].name")).containsExactly("Toán 6");
		assertThat(students.<Object>json("$.items[0].guardian")).isNull();
		assertThat(students.<Object>json("$.items[0].outstandingAmount")).isNull();
		assertThat(teacher.get(base(a) + "/students/overview?hasDebt=true").status()).isEqualTo(403);
		assertThat(teacher.get(base(a) + "/students/overview?q=0902000002").<Integer>json("$.totalItems")).isZero();

		grant("kt@example.com", TenantRole.ACCOUNTANT);
		Response forAccountant = loggedIn("kt@example.com").get(base(a) + "/students/overview");
		assertThat(forAccountant.<String>json("$.items[0].outstandingAmount")).isEqualTo("100000");
		assertThat(forAccountant.<Object>json("$.items[0].guardian")).isNull();
	}

	private List<String> names(String query) throws Exception {
		return owner.get(base(a) + "/students/overview" + query).json("$.items[*].fullName");
	}

	private String activeClass(String name) throws Exception {
		String id = owner.post(base(a) + "/classes", "{\"name\":\"" + name + "\"}").json("$.id");
		assertThat(owner.post(base(a) + "/classes/" + id + "/status", "{\"target\":\"ACTIVE\"}").status()).isEqualTo(200);
		return id;
	}

	private String student(String body) throws Exception {
		return owner.post(base(a) + "/students", body).json("$.id");
	}

	private String enroll(String classId, String studentId) throws Exception {
		Response response = owner.post(base(a) + "/classes/" + classId + "/enrollments",
				"{\"studentId\":\"" + studentId + "\",\"effectiveFrom\":\"" + PERIOD.atDay(1) + "\"}");
		assertThat(response.status()).isEqualTo(201);
		return response.json("$.id");
	}

	private String enrollmentIdOf(String classId, String studentId) throws Exception {
		List<String> ids = owner.get(base(a) + "/classes/" + classId + "/enrollments").json("$[?(@.studentId=='" + studentId + "')].id");
		return ids.getFirst();
	}

	private String session(String classId, LocalDate date) throws Exception {
		Response response = owner.post(base(a) + "/classes/" + classId + "/sessions",
				"{\"date\":\"" + date + "\",\"startTime\":\"18:00\",\"endTime\":\"19:00\"}");
		assertThat(response.status()).isEqualTo(201);
		return response.json("$.id");
	}

	private UUID grant(String email, TenantRole role) {
		UUID userId = userService.createUser(email, null, email, PASSWORD).getId();
		membershipService.grant(a.id(), userId, Set.of(role));
		return userId;
	}

	private TestHttpClient loggedIn(String email) throws Exception {
		TestHttpClient client = new TestHttpClient(port);
		client.get("/api/v1/auth/csrf");
		assertThat(client.post("/api/v1/auth/login", "{\"identifier\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}").status()).isEqualTo(200);
		return client;
	}

	private static String base(ProvisionedTenant tenant) {
		return "/api/v1/tenants/" + tenant.id();
	}

}
