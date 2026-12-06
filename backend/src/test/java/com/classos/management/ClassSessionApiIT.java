package com.classos.management;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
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

/** TASK-017: buổi học: tạo, sinh lặp tuần, đổi lịch, hủy, chồng giờ, phạm vi, cách ly, đồng thời, ràng buộc DB. */
class ClassSessionApiIT extends AbstractTenantIT {

	private static final String PASSWORD = "mat-khau-dung-123";
	private static final ZoneId VN = ZoneId.of("Asia/Ho_Chi_Minh");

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

	@Test
	@DisplayName("Tạo buổi: giờ nhận theo Asia/Ho_Chi_Minh, trả cả giờ địa phương lẫn thời điểm tuyệt đối; lớp DRAFT cũng được")
	void shouldCreateSessionInBusinessTimezone() throws Exception {
		String draft = ownerA.post(classes(a), "{\"name\":\"Lớp nháp\"}").json("$.id");
		Response created = ownerA.post(sessions(a, draft), session("2027-03-01", "18:00", "19:30", "Ôn tập"));
		assertThat(created.status()).isEqualTo(201);
		assertThat(created.<String>json("$.status")).isEqualTo("SCHEDULED");
		assertThat(created.<String>json("$.date")).isEqualTo("2027-03-01");
		assertThat(created.<String>json("$.startTime")).startsWith("18:00");
		assertThat(created.<String>json("$.endTime")).startsWith("19:30");
		assertThat(created.<String>json("$.className")).isEqualTo("Lớp nháp");
		assertThat(created.<String>json("$.note")).isEqualTo("Ôn tập");
		assertThat(OffsetDateTime.parse(created.json("$.startsAt")).toInstant())
				.isEqualTo(ZonedDateTime.of(2027, 3, 1, 18, 0, 0, 0, VN).toInstant());
		assertThat(OffsetDateTime.parse(created.json("$.endsAt")).toInstant())
				.isEqualTo(ZonedDateTime.of(2027, 3, 1, 19, 30, 0, 0, VN).toInstant());
		String id = created.json("$.id");
		assertThat(ownerA.get(sessions(a, draft) + "/" + id).<String>json("$.id")).isEqualTo(id);
		assertThat(ownerA.get(sessions(a, draft) + "/" + UUID.randomUUID()).status()).isEqualTo(404);
		assertThat(ownerA.get(sessions(a, UUID.randomUUID().toString()) + "/" + id).status()).isEqualTo(404);
	}

	@Test
	@DisplayName("Dữ liệu sai: thiếu trường, giờ kết thúc không sau giờ bắt đầu, dài quá 12 giờ, ghi chú quá dài")
	void shouldValidateSession() throws Exception {
		String classId = activeClass("Lớp");
		String path = sessions(a, classId);
		assertThat(ownerA.post(path, "{}").status()).isEqualTo(400);
		assertThat(ownerA.post(path, session("2027-03-01", "19:00", "18:00", null)).status()).isEqualTo(400);
		assertThat(ownerA.post(path, session("2027-03-01", "18:00", "18:00", null)).status()).isEqualTo(400);
		assertThat(ownerA.post(path, session("2027-03-01", "06:00", "18:30", null)).status()).isEqualTo(400);
		assertThat(ownerA.post(path, session("2027-03-01", "06:00", "18:00", null)).status()).isEqualTo(201);
		assertThat(ownerA.post(path, session("2027-04-01", "18:00", "19:00", "x".repeat(501))).status()).isEqualTo(400);
		assertThat(ownerA.post(path, "{\"date\":\"01/03/2027\",\"startTime\":\"18:00\",\"endTime\":\"19:00\"}").status()).isEqualTo(400);
	}

	@Test
	@DisplayName("Chồng giờ trong cùng lớp bị chặn (kể cả khi đổi lịch); buổi liền kề, buổi đã hủy và lớp khác thì không")
	void shouldRejectOverlappingSessions() throws Exception {
		String c1 = activeClass("Lớp 1");
		String c2 = activeClass("Lớp 2");
		String first = ownerA.post(sessions(a, c1), session("2027-03-01", "18:00", "19:30", null)).json("$.id");
		assertThat(ownerA.post(sessions(a, c1), session("2027-03-01", "18:00", "19:30", null)).status()).isEqualTo(409);
		assertThat(ownerA.post(sessions(a, c1), session("2027-03-01", "19:00", "20:00", null)).status()).isEqualTo(409);
		assertThat(ownerA.post(sessions(a, c1), session("2027-03-01", "17:00", "18:01", null)).status()).isEqualTo(409);
		assertThat(ownerA.post(sessions(a, c1), session("2027-03-01", "19:30", "21:00", null)).status()).isEqualTo(201);
		assertThat(ownerA.post(sessions(a, c2), session("2027-03-01", "18:00", "19:30", null)).status()).isEqualTo(201);

		assertThat(ownerA.post(sessions(a, c1) + "/" + first + "/cancel", "{\"reason\":\"Giáo viên bận\"}").status()).isEqualTo(200);
		assertThat(ownerA.post(sessions(a, c1), session("2027-03-01", "18:00", "19:30", null)).status()).isEqualTo(201);
	}

	@Test
	@DisplayName("Đổi lịch: khóa lạc quan, không tự chồng giờ chính mình, không chồng buổi khác; buổi đã hủy không sửa/hủy lại được")
	void shouldUpdateAndCancel() throws Exception {
		String classId = activeClass("Lớp");
		String path = sessions(a, classId);
		Response s1 = ownerA.post(path, session("2027-03-01", "18:00", "19:30", null));
		String id1 = s1.json("$.id");
		int v1 = s1.json("$.version");
		String id2 = ownerA.post(path, session("2027-03-02", "18:00", "19:30", null)).json("$.id");

		Response moved = ownerA.patch(path + "/" + id1, update("2027-03-01", "18:30", "20:00", "Dời giờ", v1));
		assertThat(moved.status()).isEqualTo(200);
		assertThat(moved.<String>json("$.startTime")).startsWith("18:30");
		assertThat(moved.<Integer>json("$.version")).isEqualTo(v1 + 1);
		assertThat(ownerA.patch(path + "/" + id1, update("2027-03-01", "18:00", "19:00", null, v1)).status()).isEqualTo(409);
		assertThat(ownerA.patch(path + "/" + id1, update("2027-03-02", "19:00", "20:00", null, v1 + 1)).status()).isEqualTo(409);
		assertThat(ownerA.patch(path + "/" + id1, update("2027-03-01", "17:00", "18:00", null, v1 + 1)).status()).isEqualTo(200);

		Response cancelled = ownerA.post(path + "/" + id2 + "/cancel", "{\"reason\":\"Nghỉ lễ\"}");
		assertThat(cancelled.<String>json("$.status")).isEqualTo("CANCELLED");
		assertThat(cancelled.<String>json("$.cancelReason")).isEqualTo("Nghỉ lễ");
		assertThat(ownerA.post(path + "/" + id2 + "/cancel", "{}").status()).isEqualTo(409);
		assertThat(ownerA.patch(path + "/" + id2, update("2027-03-05", "18:00", "19:00", null, cancelled.<Integer>json("$.version"))).status()).isEqualTo(409);
		assertThat(ownerA.post(path + "/" + id1 + "/cancel", "").<String>json("$.status")).isEqualTo("CANCELLED");
		assertThat((Object) ownerA.get(path + "/" + id1).json("$.cancelReason")).isNull();
		assertThat(ownerA.post(path + "/" + UUID.randomUUID() + "/cancel", "{}").status()).isEqualTo(404);
	}

	@Test
	@DisplayName("Trạng thái lớp: COMPLETED/ARCHIVED không nhận buổi mới; ARCHIVED không đổi lịch/hủy")
	void shouldRespectClassStatus() throws Exception {
		String classId = activeClass("Lớp");
		String sessionId = ownerA.post(sessions(a, classId), session("2027-03-01", "18:00", "19:00", null)).json("$.id");
		ownerA.post(classes(a) + "/" + classId + "/status", "{\"target\":\"COMPLETED\"}");
		assertThat(ownerA.post(sessions(a, classId), session("2027-03-02", "18:00", "19:00", null)).status()).isEqualTo(409);
		assertThat(ownerA.post(sessions(a, classId) + "/generate", generate("2027-03-01", "2027-03-31", "[\"MONDAY\"]", "18:00", "19:00")).status()).isEqualTo(409);
		assertThat(ownerA.post(sessions(a, classId) + "/" + sessionId + "/cancel", "{}").status()).isEqualTo(200);

		String other = ownerA.post(sessions(a, activeClass("Lớp B")), session("2027-03-01", "18:00", "19:00", null)).json("$.id");
		String archived = activeClass("Lớp lưu trữ");
		String archivedSession = ownerA.post(sessions(a, archived), session("2027-03-01", "18:00", "19:00", null)).json("$.id");
		ownerA.post(classes(a) + "/" + archived + "/status", "{\"target\":\"ARCHIVED\"}");
		assertThat(ownerA.post(sessions(a, archived) + "/" + archivedSession + "/cancel", "{}").status()).isEqualTo(409);
		assertThat(ownerA.get(sessions(a, archived)).<Integer>json("$.totalItems")).isEqualTo(1);
		assertThat(other).isNotBlank();
	}

	@Test
	@DisplayName("Sinh buổi lặp tuần: đúng số buổi theo thứ, chạy lại không sinh trùng, bỏ qua buổi chồng giờ, giới hạn khoảng và số buổi")
	void shouldGenerateWeeklySessions() throws Exception {
		String classId = activeClass("Lớp");
		String path = sessions(a, classId) + "/generate";
		Response generated = ownerA.post(path, generate("2027-03-01", "2027-03-31", "[\"MONDAY\",\"WEDNESDAY\"]", "18:00", "19:30"));
		assertThat(generated.status()).isEqualTo(200);
		assertThat(generated.<Integer>json("$.created")).isEqualTo(10);
		assertThat(generated.<Integer>json("$.skipped")).isZero();

		Response again = ownerA.post(path, generate("2027-03-01", "2027-03-31", "[\"MONDAY\",\"WEDNESDAY\"]", "18:00", "19:30"));
		assertThat(again.<Integer>json("$.created")).isZero();
		assertThat(again.<Integer>json("$.skipped")).isEqualTo(10);

		// Thêm thứ Sáu và một khung giờ chồng với các buổi thứ Hai: chỉ thứ Sáu được tạo.
		Response mixed = ownerA.post(path, generate("2027-03-01", "2027-03-31", "[\"MONDAY\",\"FRIDAY\"]", "19:00", "20:00"));
		assertThat(mixed.<Integer>json("$.created")).isEqualTo(4);
		assertThat(mixed.<Integer>json("$.skipped")).isEqualTo(5);
		assertThat(ownerA.get(sessions(a, classId) + "?size=100").<Integer>json("$.totalItems")).isEqualTo(14);

		assertThat(ownerA.post(path, generate("2027-03-31", "2027-03-01", "[\"MONDAY\"]", "18:00", "19:00")).status()).isEqualTo(400);
		assertThat(ownerA.post(path, generate("2027-01-01", "2028-01-02", "[\"MONDAY\"]", "18:00", "19:00")).status()).isEqualTo(400);
		assertThat(ownerA.post(path, generate("2027-01-01", "2027-12-31", "[\"MONDAY\",\"TUESDAY\",\"WEDNESDAY\",\"THURSDAY\",\"FRIDAY\",\"SATURDAY\",\"SUNDAY\"]", "18:00", "19:00")).status()).isEqualTo(400);
		assertThat(ownerA.post(path, generate("2027-03-01", "2027-03-31", "[]", "18:00", "19:00")).status()).isEqualTo(400);
		assertThat(ownerA.post(path, generate("2027-03-01", "2027-03-31", "[\"FUNDAY\"]", "18:00", "19:00")).status()).isEqualTo(400);
		assertThat(ownerA.post(path, generate("2027-03-01", "2027-03-31", "[\"MONDAY\"]", "19:00", "18:00")).status()).isEqualTo(400);
	}

	@Test
	@DisplayName("Danh sách và lịch: lọc theo khoảng ngày (theo giờ địa phương), trạng thái, lớp; lịch bắt buộc có from/to ≤ 93 ngày; phân trang")
	void shouldListAndFilter() throws Exception {
		String c1 = activeClass("Toán");
		String c2 = activeClass("Văn");
		ownerA.post(sessions(a, c1), session("2027-03-01", "00:30", "01:30", null));
		ownerA.post(sessions(a, c1), session("2027-03-01", "23:00", "23:59", null));
		String cancelled = ownerA.post(sessions(a, c1), session("2027-03-02", "18:00", "19:00", null)).json("$.id");
		ownerA.post(sessions(a, c1) + "/" + cancelled + "/cancel", "{}");
		ownerA.post(sessions(a, c2), session("2027-03-02", "18:00", "19:00", null));

		assertThat(ownerA.get(sessions(a, c1) + "?from=2027-03-01&to=2027-03-01").<Integer>json("$.totalItems")).isEqualTo(2);
		assertThat(ownerA.get(sessions(a, c1) + "?from=2027-03-02&to=2027-03-02").<Integer>json("$.totalItems")).isEqualTo(1);
		assertThat(ownerA.get(sessions(a, c1) + "?status=CANCELLED").<Integer>json("$.totalItems")).isEqualTo(1);
		assertThat(ownerA.get(sessions(a, c1) + "?status=LA").status()).isEqualTo(400);
		assertThat(ownerA.get(sessions(a, c1) + "?from=2027-03-05&to=2027-03-01").status()).isEqualTo(400);
		assertThat(ownerA.get(sessions(a, c1) + "?size=2&page=1").<List<Object>>json("$.items")).hasSize(1);

		assertThat(ownerA.get(sessions(a) + "?from=2027-03-01&to=2027-03-31").<Integer>json("$.totalItems")).isEqualTo(4);
		assertThat(ownerA.get(sessions(a) + "?from=2027-03-01&to=2027-03-31&classId=" + c2).<List<String>>json("$.items[*].className")).containsExactly("Văn");
		assertThat(ownerA.get(sessions(a) + "?from=2027-03-01&to=2027-03-31&status=SCHEDULED").<Integer>json("$.totalItems")).isEqualTo(3);
		assertThat(ownerA.get(sessions(a) + "?from=2027-03-01&to=2027-03-31").<List<String>>json("$.items[*].date"))
				.isSortedAccordingTo(String::compareTo);
		assertThat(ownerA.get(sessions(a)).status()).isEqualTo(400);
		assertThat(ownerA.get(sessions(a) + "?from=2027-03-01").status()).isEqualTo(400);
		assertThat(ownerA.get(sessions(a) + "?from=2027-01-01&to=2027-06-01").status()).isEqualTo(400);
		assertThat(ownerA.get(sessions(a) + "?from=2027-03-01&to=2027-03-31&classId=" + UUID.randomUUID()).status()).isEqualTo(404);
	}

	@Test
	@DisplayName("Quyền: quản lý tạo được; kế toán chỉ xem; giáo viên chỉ xem lịch lớp mình dạy (chưa gắn hồ sơ thì không thấy gì)")
	void shouldEnforceRolesAndTeacherScope() throws Exception {
		String mine = activeClass("Lớp của GV");
		String other = activeClass("Lớp khác");
		ownerA.post(sessions(a, mine), session("2027-03-01", "18:00", "19:00", null));
		String otherSession = ownerA.post(sessions(a, other), session("2027-03-01", "18:00", "19:00", null)).json("$.id");

		grant(a, "ql@example.com", TenantRole.MANAGER);
		grant(a, "kt@example.com", TenantRole.ACCOUNTANT);
		grant(a, "gv@example.com", TenantRole.TEACHER);
		TestHttpClient manager = loggedIn("ql@example.com");
		TestHttpClient accountant = loggedIn("kt@example.com");
		TestHttpClient teacher = loggedIn("gv@example.com");

		assertThat(manager.post(sessions(a, mine), session("2027-03-02", "18:00", "19:00", null)).status()).isEqualTo(201);
		assertThat(accountant.get(sessions(a) + "?from=2027-03-01&to=2027-03-31").<Integer>json("$.totalItems")).isEqualTo(3);
		assertThat(accountant.post(sessions(a, mine), session("2027-03-03", "18:00", "19:00", null)).status()).isEqualTo(403);
		assertThat(accountant.post(sessions(a, mine) + "/generate", generate("2027-03-01", "2027-03-31", "[\"MONDAY\"]", "18:00", "19:00")).status()).isEqualTo(403);
		assertThat(teacher.post(sessions(a, mine), session("2027-03-03", "18:00", "19:00", null)).status()).isEqualTo(403);
		assertThat(teacher.post(sessions(a, mine) + "/" + otherSession + "/cancel", "{}").status()).isEqualTo(403);
		assertThat(new TestHttpClient(port).get(sessions(a)).status()).isEqualTo(401);

		// Chưa gắn hồ sơ giáo viên: không thấy gì.
		assertThat(teacher.get(sessions(a) + "?from=2027-03-01&to=2027-03-31").<Integer>json("$.totalItems")).isZero();
		assertThat(teacher.get(sessions(a, mine)).status()).isEqualTo(404);

		String teacherId = ownerA.post(base(a) + "/teachers", "{\"fullName\":\"Cô Lan\"}").json("$.id");
		String userId = userService.findActiveByIdentifier("gv@example.com").orElseThrow().getId().toString();
		assertThat(ownerA.put(base(a) + "/members/" + userId + "/teacher", "{\"teacherId\":\"" + teacherId + "\"}").status()).isEqualTo(200);
		ownerA.put(classes(a) + "/" + mine + "/teachers/" + teacherId, "{}");
		assertThat(teacher.get(sessions(a) + "?from=2027-03-01&to=2027-03-31").<List<String>>json("$.items[*].className"))
				.containsExactly("Lớp của GV", "Lớp của GV");
		assertThat(teacher.get(sessions(a, mine)).<Integer>json("$.totalItems")).isEqualTo(2);
		assertThat(teacher.get(sessions(a, other)).status()).isEqualTo(404);
		assertThat(teacher.get(sessions(a, other) + "/" + otherSession).status()).isEqualTo(404);
		assertThat(teacher.get(sessions(a) + "?from=2027-03-01&to=2027-03-31&classId=" + other).status()).isEqualTo(404);
	}

	@Test
	@DisplayName("Cách ly tenant: không đọc/tạo/hủy buổi của lớp tổ chức khác dù biết id")
	void shouldIsolateTenants() throws Exception {
		TestHttpClient ownerB = loggedIn("chu.b@example.com");
		String classB = ownerB.post(classes(b), "{\"name\":\"Lớp của B\"}").json("$.id");
		ownerB.post(classes(b) + "/" + classB + "/status", "{\"target\":\"ACTIVE\"}");
		String sessionB = ownerB.post(sessions(b, classB), session("2027-03-01", "18:00", "19:00", null)).json("$.id");

		assertThat(ownerA.get(sessions(a, classB)).status()).isEqualTo(404);
		assertThat(ownerA.get(sessions(a, classB) + "/" + sessionB).status()).isEqualTo(404);
		assertThat(ownerA.post(sessions(a, classB), session("2027-03-02", "18:00", "19:00", null)).status()).isEqualTo(404);
		assertThat(ownerA.post(sessions(a, classB) + "/" + sessionB + "/cancel", "{}").status()).isEqualTo(404);
		assertThat(ownerA.get(sessions(a) + "?from=2027-03-01&to=2027-03-31").<Integer>json("$.totalItems")).isZero();
		assertThat(ownerA.get(sessions(b, classB)).status()).isEqualTo(404);
		assertThat(ownerB.get(sessions(b) + "?from=2027-03-01&to=2027-03-31").<Integer>json("$.totalItems")).isEqualTo(1);
		// Buổi của lớp A không truy cập được qua đường dẫn lớp khác cùng tenant.
		String classA = activeClass("Lớp A");
		String classA2 = activeClass("Lớp A2");
		String sessionA = ownerA.post(sessions(a, classA), session("2027-03-01", "18:00", "19:00", null)).json("$.id");
		assertThat(ownerA.get(sessions(a, classA2) + "/" + sessionA).status()).isEqualTo(404);
		assertThat(ownerA.post(sessions(a, classA2) + "/" + sessionA + "/cancel", "{}").status()).isEqualTo(404);
	}

	@Test
	@DisplayName("Hai yêu cầu tạo buổi trùng/chồng giờ đồng thời: đúng một thành công")
	void shouldAllowOnlyOneOverlappingSessionUnderConcurrency() throws Exception {
		String classId = activeClass("Lớp");
		TestHttpClient client1 = loggedIn("chu.a@example.com");
		TestHttpClient client2 = loggedIn("chu.a@example.com");
		ExecutorService pool = Executors.newFixedThreadPool(2);
		try {
			for (int day = 1; day <= 5; day++) {
				String date = "2027-03-0" + day;
				String path = sessions(a, classId);
				List<Callable<Integer>> calls = List.of(
						() -> client1.post(path, session(date, "18:00", "19:30", null)).status(),
						() -> client2.post(path, session(date, "19:00", "20:00", null)).status());
				List<Integer> statuses = new ArrayList<>();
				for (Future<Integer> result : pool.invokeAll(calls)) {
					statuses.add(result.get());
				}
				assertThat(statuses).containsExactlyInAnyOrder(201, 409);
			}
			assertThat(((Number) TestPostgres.scalar("SELECT count(*) FROM \"" + a.schema() + "\".class_sessions")).intValue()).isEqualTo(5);
		}
		finally {
			pool.shutdownNow();
		}
	}

	@Test
	@DisplayName("DB tự bảo vệ: giờ ngược, quá 12 giờ, trạng thái lạ, hủy không có thời điểm, lý do khi chưa hủy, trùng giờ bắt đầu, lớp không tồn tại")
	void shouldEnforceConstraintsInDatabase() throws Exception {
		String classId = activeClass("Lớp");
		String schema = "\"" + a.schema() + "\"";
		String insert = "INSERT INTO " + schema + ".class_sessions (class_id, starts_at, ends_at, status, cancel_reason, cancelled_at) VALUES ('" + classId + "', %s)";
		TestPostgres.execute(String.format(insert, "'2027-03-01 18:00+07', '2027-03-01 19:00+07', 'SCHEDULED', NULL, NULL"));
		assertSqlRejected(String.format(insert, "'2027-03-01 18:00+07', '2027-03-01 19:30+07', 'SCHEDULED', NULL, NULL"));
		assertSqlRejected(String.format(insert, "'2027-03-02 19:00+07', '2027-03-02 18:00+07', 'SCHEDULED', NULL, NULL"));
		assertSqlRejected(String.format(insert, "'2027-03-02 06:00+07', '2027-03-02 18:01+07', 'SCHEDULED', NULL, NULL"));
		assertSqlRejected(String.format(insert, "'2027-03-02 18:00+07', '2027-03-02 19:00+07', 'KHAC', NULL, NULL"));
		assertSqlRejected(String.format(insert, "'2027-03-02 18:00+07', '2027-03-02 19:00+07', 'CANCELLED', NULL, NULL"));
		assertSqlRejected(String.format(insert, "'2027-03-02 18:00+07', '2027-03-02 19:00+07', 'SCHEDULED', 'lý do', NULL"));
		assertSqlRejected(String.format(insert, "'2027-03-02 18:00+07', '2027-03-02 19:00+07', 'SCHEDULED', NULL, now()"));
		// Buổi đã hủy không chiếm chỗ của unique "cùng giờ bắt đầu".
		TestPostgres.execute(String.format(insert, "'2027-03-01 18:00+07', '2027-03-01 19:00+07', 'CANCELLED', 'nghỉ', now()"));
		assertSqlRejected("INSERT INTO " + schema + ".class_sessions (class_id, starts_at, ends_at) VALUES ('" + UUID.randomUUID() + "', now(), now() + interval '1 hour')");
		assertThat(((Number) TestPostgres.scalar("SELECT count(*) FROM pg_constraint WHERE conname = 'uq_class_sessions_id_class' AND connamespace = ?::regnamespace", schema)).intValue()).isEqualTo(1);
	}

	private static void assertSqlRejected(String sql) {
		assertThatThrownBy(() -> TestPostgres.execute(sql)).as(sql).isInstanceOf(SQLException.class);
	}

	// ---------- Hỗ trợ ----------

	private static String session(String date, String start, String end, String note) {
		return "{\"date\":\"" + date + "\",\"startTime\":\"" + start + "\",\"endTime\":\"" + end + "\""
				+ (note == null ? "" : ",\"note\":\"" + note + "\"") + "}";
	}

	private static String update(String date, String start, String end, String note, long version) {
		return "{\"date\":\"" + date + "\",\"startTime\":\"" + start + "\",\"endTime\":\"" + end + "\""
				+ (note == null ? "" : ",\"note\":\"" + note + "\"") + ",\"version\":" + version + "}";
	}

	private static String generate(String from, String to, String weekdays, String start, String end) {
		return "{\"fromDate\":\"" + from + "\",\"toDate\":\"" + to + "\",\"weekdays\":" + weekdays + ",\"startTime\":\"" + start + "\",\"endTime\":\"" + end + "\"}";
	}

	private String activeClass(String name) throws Exception {
		String id = ownerA.post(classes(a), "{\"name\":\"" + name + "\"}").json("$.id");
		assertThat(ownerA.post(classes(a) + "/" + id + "/status", "{\"target\":\"ACTIVE\"}").status()).isEqualTo(200);
		return id;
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

	private static String sessions(ProvisionedTenant tenant) {
		return base(tenant) + "/sessions";
	}

	private static String sessions(ProvisionedTenant tenant, String classId) {
		return classes(tenant) + "/" + classId + "/sessions";
	}

}
