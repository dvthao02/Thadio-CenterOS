package com.classos.management;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.ZoneId;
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

/** TASK-018: điểm danh, chốt buổi, điều chỉnh sau chốt + audit, phạm vi giáo viên, cách ly, đồng thời, ràng buộc DB. */
class AttendanceApiIT extends AbstractTenantIT {

	private static final String PASSWORD = "mat-khau-dung-123";
	private static final LocalDate TODAY = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));
	private static final LocalDate SESSION_DATE = TODAY.minusDays(3);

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
	@DisplayName("Danh sách điểm danh: chỉ ghi danh còn hiệu lực trong ngày học (bắt đầu sau ngày học thì chưa, kết thúc trước ngày học thì hết, kết thúc đúng ngày học thì còn); ban đầu chưa ai được điểm danh")
	void shouldBuildRosterFromEnrollmentsEffectiveOnSessionDate() throws Exception {
		Fixture f = fixture();
		Response sheet = ownerA.get(f.attendance());
		assertThat(sheet.status()).isEqualTo(200);
		assertThat(sheet.<String>json("$.sessionStatus")).isEqualTo("SCHEDULED");
		assertThat(sheet.<String>json("$.date")).isEqualTo(SESSION_DATE.toString());
		assertThat(sheet.<List<String>>json("$.items[*].studentName")).containsExactly("An", "Bình");
		assertThat(sheet.<Integer>json("$.totalStudents")).isEqualTo(2);
		assertThat(sheet.<Integer>json("$.markedCount")).isZero();
		assertThat(sheet.<List<Object>>json("$.items[?(@.status != null)]")).isEmpty();
		assertThat(ownerA.get(attendance(a, f.classId, UUID.randomUUID().toString())).status()).isEqualTo(404);
	}

	@Test
	@DisplayName("Điểm danh hàng loạt: đủ bốn trạng thái, ghi đè khi gửi lại, gửi lại cùng nội dung là idempotent; lưu người điểm danh")
	void shouldMarkAndOverwriteAttendance() throws Exception {
		Fixture f = fixture();
		String body = marks(f.an, "PRESENT", null, f.binh, "ABSENT_EXCUSED", "Ốm");
		Response first = ownerA.put(f.attendance(), body);
		assertThat(first.status()).isEqualTo(200);
		assertThat(first.<Integer>json("$.markedCount")).isEqualTo(2);
		assertThat(first.<List<String>>json("$.items[*].status")).containsExactly("PRESENT", "ABSENT_EXCUSED");
		assertThat(first.<List<String>>json("$.items[*].note").get(1)).isEqualTo("Ốm");
		assertThat(first.<String>json("$.items[0].markedBy")).isEqualTo(ownerUserId());

		assertThat(ownerA.put(f.attendance(), body).<Integer>json("$.markedCount")).isEqualTo(2);
		Response changed = ownerA.put(f.attendance(), marks(f.an, "LATE", "Trễ 10 phút", f.binh, "ABSENT_UNEXCUSED", null));
		assertThat(changed.<List<String>>json("$.items[*].status")).containsExactly("LATE", "ABSENT_UNEXCUSED");
		assertThat((Object) changed.json("$.items[1].note")).isNull();
		assertThat(rowCount("attendance")).isEqualTo(2);
		// Gửi một phần: học viên còn lại giữ nguyên.
		Response partial = ownerA.put(f.attendance(), marks(f.an, "PRESENT", null));
		assertThat(partial.<List<String>>json("$.items[*].status")).containsExactly("PRESENT", "ABSENT_UNEXCUSED");
	}

	@Test
	@DisplayName("Dữ liệu sai: rỗng, trùng ghi danh, ghi danh ngoài danh sách (ngoài ngày hiệu lực, lớp khác, tổ chức khác), trạng thái lạ, ghi chú quá dài")
	void shouldValidateMarks() throws Exception {
		Fixture f = fixture();
		String otherClass = activeClass("Lớp khác");
		String otherStudent = student("Học viên lớp khác");
		String otherEnrollment = enroll(otherClass, otherStudent, SESSION_DATE.minusDays(5));
		TestHttpClient ownerB = loggedIn("chu.b@example.com");
		String classB = ownerB.post(classes(b), "{\"name\":\"B\"}").json("$.id");
		ownerB.post(classes(b) + "/" + classB + "/status", "{\"target\":\"ACTIVE\"}");
		String studentB = ownerB.post(base(b) + "/students", "{\"fullName\":\"HV B\"}").json("$.id");
		String enrollmentB = ownerB.post(classes(b) + "/" + classB + "/enrollments", "{\"studentId\":\"" + studentB + "\"}").json("$.id");

		assertThat(ownerA.put(f.attendance(), "{\"marks\":[]}").status()).isEqualTo(400);
		assertThat(ownerA.put(f.attendance(), "{}").status()).isEqualTo(400);
		assertThat(ownerA.put(f.attendance(), marks(f.an, "PRESENT", null, f.an, "LATE", null)).status()).isEqualTo(400);
		assertThat(ownerA.put(f.attendance(), marks(f.late, "PRESENT", null)).status()).isEqualTo(400);
		assertThat(ownerA.put(f.attendance(), marks(f.expired, "PRESENT", null)).status()).isEqualTo(400);
		assertThat(ownerA.put(f.attendance(), marks(otherEnrollment, "PRESENT", null)).status()).isEqualTo(400);
		assertThat(ownerA.put(f.attendance(), marks(enrollmentB, "PRESENT", null)).status()).isEqualTo(400);
		assertThat(ownerA.put(f.attendance(), marks(f.an, "VANG_MAT", null)).status()).isEqualTo(400);
		assertThat(ownerA.put(f.attendance(), marks(f.an, "PRESENT", "x".repeat(301))).status()).isEqualTo(400);
		assertThat(ownerA.put(f.attendance(), "{\"marks\":[{\"status\":\"PRESENT\"}]}").status()).isEqualTo(400);
		// Một yêu cầu có một dòng sai thì không dòng nào được ghi.
		assertThat(ownerA.put(f.attendance(), marks(f.an, "PRESENT", null, otherEnrollment, "PRESENT", null)).status()).isEqualTo(400);
		assertThat(rowCount("attendance")).isZero();
	}

	@Test
	@DisplayName("Trạng thái buổi: buổi tương lai, buổi đã hủy, buổi đã chốt và lớp lưu trữ đều không điểm danh được")
	void shouldRefuseMarkingWhenSessionNotOpen() throws Exception {
		Fixture f = fixture();
		String futureSession = ownerA.post(sessions(a, f.classId), session(TODAY.plusDays(2), "18:00", "19:00")).json("$.id");
		assertThat(ownerA.put(attendance(a, f.classId, futureSession), marks(f.an, "PRESENT", null)).status()).isEqualTo(409);
		assertThat(ownerA.post(attendanceBase(a, f.classId, futureSession) + "/complete", "{}").status()).isEqualTo(409);

		String cancelled = ownerA.post(sessions(a, f.classId), session(SESSION_DATE.minusDays(1), "18:00", "19:00")).json("$.id");
		ownerA.post(sessions(a, f.classId) + "/" + cancelled + "/cancel", "{}");
		assertThat(ownerA.put(attendance(a, f.classId, cancelled), marks(f.an, "PRESENT", null)).status()).isEqualTo(409);

		ownerA.put(f.attendance(), marks(f.an, "PRESENT", null, f.binh, "LATE", null));
		assertThat(ownerA.post(f.complete(), "{}").status()).isEqualTo(200);
		assertThat(ownerA.put(f.attendance(), marks(f.an, "ABSENT_UNEXCUSED", null)).status()).isEqualTo(409);

		String archivedClass = activeClass("Lớp lưu trữ");
		String archivedStudent = student("HV");
		String archivedEnrollment = enroll(archivedClass, archivedStudent, SESSION_DATE.minusDays(5));
		String archivedSession = ownerA.post(sessions(a, archivedClass), session(SESSION_DATE, "18:00", "19:00")).json("$.id");
		ownerA.post(classes(a) + "/" + archivedClass + "/status", "{\"target\":\"ARCHIVED\"}");
		assertThat(ownerA.put(attendance(a, archivedClass, archivedSession), marks(archivedEnrollment, "PRESENT", null)).status()).isEqualTo(409);
	}

	@Test
	@DisplayName("Chốt buổi: phải điểm danh đủ mới chốt được (chưa điểm danh không bị coi là vắng); chốt xong ghi audit, không chốt lại và không điểm danh tiếp")
	void shouldCompleteSessionOnlyWhenFullyMarked() throws Exception {
		Fixture f = fixture();
		ownerA.put(f.attendance(), marks(f.an, "PRESENT", null));
		Response notYet = ownerA.post(f.complete(), "{}");
		assertThat(notYet.status()).isEqualTo(409);
		assertThat(notYet.<String>json("$.detail")).contains("1 học viên chưa điểm danh");
		assertThat(sessionStatus(f)).isEqualTo("SCHEDULED");

		ownerA.put(f.attendance(), marks(f.binh, "ABSENT_EXCUSED", null));
		Response done = ownerA.post(f.complete(), "{}");
		assertThat(done.status()).isEqualTo(200);
		assertThat(done.<String>json("$.sessionStatus")).isEqualTo("COMPLETED");
		assertThat(sessionStatus(f)).isEqualTo("COMPLETED");
		assertThat(ownerA.post(f.complete(), "{}").status()).isEqualTo(409);
		assertThat(ownerA.patch(sessions(a, f.classId) + "/" + f.sessionId, "{\"date\":\"" + SESSION_DATE + "\",\"startTime\":\"18:00\",\"endTime\":\"19:30\",\"version\":0}").status()).isEqualTo(409);
		assertThat(ownerA.post(sessions(a, f.classId) + "/" + f.sessionId + "/cancel", "{}").status()).isEqualTo(409);

		List<Object[]> events = auditRows("attendance.session_completed");
		assertThat(events).hasSize(1);
		assertThat(events.get(0)[0]).isEqualTo(UUID.fromString(ownerUserId()));
		assertThat(events.get(0)[1]).isEqualTo(UUID.fromString(f.sessionId));
	}

	@Test
	@DisplayName("Buổi không có học viên nào vẫn chốt được")
	void shouldCompleteEmptySession() throws Exception {
		String classId = activeClass("Lớp trống");
		String sessionId = ownerA.post(sessions(a, classId), session(SESSION_DATE, "18:00", "19:00")).json("$.id");
		Response done = ownerA.post(attendanceBase(a, classId, sessionId) + "/complete", "{}");
		assertThat(done.status()).isEqualTo(200);
		assertThat(done.<Integer>json("$.totalStudents")).isZero();
	}

	@Test
	@DisplayName("Điều chỉnh sau chốt: chỉ OWNER/MANAGER, bắt buộc lý do, chỉ buổi đã chốt, phải có thay đổi thật; mỗi thay đổi ghi audit cùng lý do và giá trị cũ/mới; bổ sung được ghi danh vào sau")
	void shouldAdjustAfterCompletionWithAudit() throws Exception {
		Fixture f = fixture();
		String adjust = f.attendance() + "/adjust";
		assertThat(ownerA.post(adjust, adjustBody("Nhầm", f.an, "LATE", null)).status()).isEqualTo(409);

		ownerA.put(f.attendance(), marks(f.an, "PRESENT", null, f.binh, "ABSENT_UNEXCUSED", null));
		ownerA.post(f.complete(), "{}");

		grant(a, "ql@example.com", TenantRole.MANAGER);
		grant(a, "kt@example.com", TenantRole.ACCOUNTANT);
		grant(a, "gv@example.com", TenantRole.TEACHER);
		assertThat(loggedIn("kt@example.com").post(adjust, adjustBody("x", f.an, "LATE", null)).status()).isEqualTo(403);
		assertThat(loggedIn("gv@example.com").post(adjust, adjustBody("x", f.an, "LATE", null)).status()).isEqualTo(403);

		assertThat(ownerA.post(adjust, "{\"marks\":[{\"enrollmentId\":\"" + f.an + "\",\"status\":\"LATE\"}]}").status()).isEqualTo(400);
		assertThat(ownerA.post(adjust, adjustBody("  ", f.an, "LATE", null)).status()).isEqualTo(400);
		assertThat(ownerA.post(adjust, adjustBody("Không đổi", f.an, "PRESENT", null)).status()).isEqualTo(400);

		Response manager = loggedIn("ql@example.com").post(adjust, adjustBody("Phụ huynh báo có xin phép", f.binh, "ABSENT_EXCUSED", "Đã gọi điện"));
		assertThat(manager.status()).isEqualTo(200);
		assertThat(manager.<String>json("$.sessionStatus")).isEqualTo("COMPLETED");
		assertThat(manager.<List<String>>json("$.items[*].status")).containsExactly("PRESENT", "ABSENT_EXCUSED");

		List<Object[]> events = auditRows("attendance.adjusted");
		assertThat(events).hasSize(1);
		Object[] event = events.get(0);
		assertThat(event[2]).isEqualTo(f.binh + ":ABSENT_UNEXCUSED");
		assertThat(event[3]).isEqualTo(f.binh + ":ABSENT_EXCUSED");
		assertThat(event[4]).isEqualTo("Phụ huynh báo có xin phép");

		// Ghi danh lùi ngày được thêm sau khi chốt: xuất hiện là "chưa điểm danh" và bổ sung được qua điều chỉnh (cũ = UNMARKED).
		String lateStudent = student("Chi");
		String lateEnrollment = enroll(f.classId, lateStudent, SESSION_DATE.minusDays(1));
		assertThat(ownerA.get(f.attendance()).<Integer>json("$.markedCount")).isEqualTo(2);
		assertThat(ownerA.get(f.attendance()).<Integer>json("$.totalStudents")).isEqualTo(3);
		assertThat(ownerA.post(adjust, adjustBody("Bổ sung", lateEnrollment, "PRESENT", null)).status()).isEqualTo(200);
		assertThat(auditRows("attendance.adjusted")).hasSize(2);
		assertThat(auditRows("attendance.adjusted").get(1)[2]).isEqualTo(lateEnrollment + ":UNMARKED");
	}

	@Test
	@DisplayName("Giáo viên chỉ điểm danh lớp mình dạy; lớp khác hoặc chưa gắn hồ sơ thì 404; kế toán không xem được điểm danh; chưa đăng nhập 401")
	void shouldEnforceTeacherScopeAndRoles() throws Exception {
		Fixture f = fixture();
		String otherClass = activeClass("Lớp người khác");
		String otherSession = ownerA.post(sessions(a, otherClass), session(SESSION_DATE, "18:00", "19:00")).json("$.id");
		grant(a, "gv@example.com", TenantRole.TEACHER);
		grant(a, "kt@example.com", TenantRole.ACCOUNTANT);
		TestHttpClient teacher = loggedIn("gv@example.com");

		assertThat(teacher.get(f.attendance()).status()).isEqualTo(404);
		assertThat(teacher.put(f.attendance(), marks(f.an, "PRESENT", null)).status()).isEqualTo(404);

		String teacherId = ownerA.post(base(a) + "/teachers", "{\"fullName\":\"Cô Lan\"}").json("$.id");
		String userId = userService.findActiveByIdentifier("gv@example.com").orElseThrow().getId().toString();
		ownerA.put(base(a) + "/members/" + userId + "/teacher", "{\"teacherId\":\"" + teacherId + "\"}");
		ownerA.put(classes(a) + "/" + f.classId + "/teachers/" + teacherId, "{}");

		assertThat(teacher.get(f.attendance()).status()).isEqualTo(200);
		assertThat(teacher.put(f.attendance(), marks(f.an, "PRESENT", null, f.binh, "LATE", null)).status()).isEqualTo(200);
		assertThat(teacher.get(attendance(a, otherClass, otherSession)).status()).isEqualTo(404);
		assertThat(teacher.put(attendance(a, otherClass, otherSession), marks(f.an, "PRESENT", null)).status()).isEqualTo(404);
		assertThat(teacher.post(attendanceBase(a, otherClass, otherSession) + "/complete", "{}").status()).isEqualTo(404);
		assertThat(teacher.post(f.complete(), "{}").status()).isEqualTo(200);

		assertThat(loggedIn("kt@example.com").get(f.attendance()).status()).isEqualTo(403);
		assertThat(new TestHttpClient(port).get(f.attendance()).status()).isEqualTo(401);
		assertThat(auditRows("attendance.session_completed").get(0)[0]).isEqualTo(UUID.fromString(userId));
	}

	@Test
	@DisplayName("Vừa giáo viên vừa kế toán: điểm danh vẫn chỉ lớp mình dạy, phần tài chính vẫn toàn tổ chức")
	void shouldNotWidenTeacherScopeByAnotherRole() throws Exception {
		Fixture f = fixture();
		String otherClass = activeClass("Lớp người khác");
		String otherSession = ownerA.post(sessions(a, otherClass), session(SESSION_DATE, "18:00", "19:00")).json("$.id");
		grant(a, "gvkt@example.com", TenantRole.TEACHER);
		String userId = userService.findActiveByIdentifier("gvkt@example.com").orElseThrow().getId().toString();
		String teacherId = ownerA.post(base(a) + "/teachers", "{\"fullName\":\"Cô Lan\"}").json("$.id");
		ownerA.put(base(a) + "/members/" + userId + "/teacher", "{\"teacherId\":\"" + teacherId + "\"}");
		ownerA.put(classes(a) + "/" + f.classId + "/teachers/" + teacherId, "{}");
		membershipService.replaceRoles(a.id(), UUID.fromString(userId), Set.of(TenantRole.TEACHER, TenantRole.ACCOUNTANT));
		TestHttpClient both = loggedIn("gvkt@example.com");

		assertThat(both.get(f.attendance()).status()).isEqualTo(200);
		assertThat(both.put(f.attendance(), marks(f.an, "PRESENT", null)).status()).isEqualTo(200);
		assertThat(both.get(attendance(a, otherClass, otherSession)).status()).isEqualTo(404);
		assertThat(both.put(attendance(a, otherClass, otherSession), marks(f.an, "PRESENT", null)).status()).isEqualTo(404);
		assertThat(both.post(attendanceBase(a, otherClass, otherSession) + "/complete", "{}").status()).isEqualTo(404);
		// Quyền do vai kế toán cấp (xem lớp, hóa đơn) vẫn theo phạm vi toàn tổ chức.
		assertThat(both.get(classes(a)).<Integer>json("$.totalItems")).isEqualTo(2);
		assertThat(both.get(base(a) + "/invoices").status()).isEqualTo(200);
	}

	@Test
	@DisplayName("Cách ly tenant: không xem/điểm danh/chốt buổi của lớp tổ chức khác dù biết id")
	void shouldIsolateTenants() throws Exception {
		Fixture f = fixture();
		TestHttpClient ownerB = loggedIn("chu.b@example.com");
		assertThat(ownerB.get(attendance(b, f.classId, f.sessionId)).status()).isEqualTo(404);
		assertThat(ownerB.put(attendance(b, f.classId, f.sessionId), marks(f.an, "PRESENT", null)).status()).isEqualTo(404);
		assertThat(ownerB.post(attendanceBase(b, f.classId, f.sessionId) + "/complete", "{}").status()).isEqualTo(404);
		assertThat(ownerA.get(attendance(a, f.classId, f.sessionId)).status()).isEqualTo(200);
		assertThat(rowCount("attendance")).isZero();
	}

	@Test
	@DisplayName("Đồng thời: hai yêu cầu điểm danh cùng học viên không sinh hai bản ghi; điểm danh và chốt cùng lúc luôn cho kết quả nhất quán")
	void shouldStayConsistentUnderConcurrency() throws Exception {
		Fixture f = fixture();
		TestHttpClient client1 = loggedIn("chu.a@example.com");
		TestHttpClient client2 = loggedIn("chu.a@example.com");
		ExecutorService pool = Executors.newFixedThreadPool(2);
		try {
			List<Callable<Integer>> markBoth = List.of(
					() -> client1.put(f.attendance(), marks(f.an, "PRESENT", null, f.binh, "LATE", null)).status(),
					() -> client2.put(f.attendance(), marks(f.an, "ABSENT_UNEXCUSED", null, f.binh, "ABSENT_EXCUSED", null)).status());
			assertThat(statuses(pool, markBoth)).containsExactly(200, 200);
			assertThat(rowCount("attendance")).isEqualTo(2);

			// Điểm danh lại và chốt cùng lúc: sau đó bản ghi vẫn đủ và buổi đã chốt; lệnh điểm danh nếu thua thì bị từ chối 409.
			List<Callable<Integer>> markAndComplete = List.of(
					() -> client1.put(f.attendance(), marks(f.an, "PRESENT", null)).status(),
					() -> client2.post(f.complete(), "{}").status());
			List<Integer> results = statuses(pool, markAndComplete);
			assertThat(results.get(1)).isEqualTo(200);
			assertThat(results.get(0)).isIn(200, 409);
			assertThat(rowCount("attendance")).isEqualTo(2);
			assertThat(sessionStatus(f)).isEqualTo("COMPLETED");
			assertThat(auditRows("attendance.session_completed")).hasSize(1);
		}
		finally {
			pool.shutdownNow();
		}
	}

	@Test
	@DisplayName("DB tự bảo vệ: trùng (buổi, ghi danh), ghi danh/buổi khác lớp, trạng thái lạ, ghi chú quá dài, chốt thiếu người chốt; runtime không sửa/xóa được audit")
	void shouldEnforceConstraintsInDatabase() throws Exception {
		Fixture f = fixture();
		String otherClass = activeClass("Lớp khác");
		String otherEnrollment = enroll(otherClass, student("HV khác"), SESSION_DATE.minusDays(5));
		String schema = "\"" + a.schema() + "\"";
		String insert = "INSERT INTO " + schema + ".attendance (class_id, class_session_id, enrollment_id, status, note, marked_by) VALUES ('"
				+ f.classId + "', '" + f.sessionId + "', '%s', '%s', %s, '" + UUID.randomUUID() + "')";

		TestPostgres.execute(String.format(insert, f.an, "PRESENT", "NULL"));
		assertSqlRejected(String.format(insert, f.an, "LATE", "NULL"));
		assertSqlRejected(String.format(insert, otherEnrollment, "PRESENT", "NULL"));
		assertSqlRejected(String.format(insert, f.binh, "KHAC", "NULL"));
		assertSqlRejected(String.format(insert, f.binh, "PRESENT", "'" + "x".repeat(301) + "'"));
		assertSqlRejected("INSERT INTO " + schema + ".attendance (class_id, class_session_id, enrollment_id, status, marked_by) VALUES ('"
				+ otherClass + "', '" + f.sessionId + "', '" + otherEnrollment + "', 'PRESENT', '" + UUID.randomUUID() + "')");
		assertSqlRejected("UPDATE " + schema + ".class_sessions SET status = 'COMPLETED', completed_at = now() WHERE id = '" + f.sessionId + "'");
		assertSqlRejected("UPDATE " + schema + ".class_sessions SET completed_at = now(), completed_by = '" + UUID.randomUUID() + "' WHERE id = '" + f.sessionId + "'");

		try (Connection connection = TestPostgres.connect(TestPostgres.TENANT_USER, TestPostgres.TENANT_PW); Statement statement = connection.createStatement()) {
			statement.execute("SET search_path = " + schema);
			statement.execute("INSERT INTO audit_events (action, entity_type, entity_id) VALUES ('test.inserted', 'probe', gen_random_uuid())");
			assertThatThrownBy(() -> statement.execute("UPDATE audit_events SET reason = 'sửa'")).isInstanceOf(SQLException.class);
			assertThatThrownBy(() -> statement.execute("DELETE FROM audit_events")).isInstanceOf(SQLException.class);
			assertThatThrownBy(() -> statement.execute("TRUNCATE audit_events")).isInstanceOf(SQLException.class);
		}
		assertSqlRejected("INSERT INTO " + schema + ".audit_events (action, entity_type, entity_id) VALUES ('Sai Dinh Dang', 'probe', gen_random_uuid())");
	}

	@Test
	@DisplayName("Ma trận quyền mới: attendance.adjust chỉ OWNER và MANAGER")
	void shouldGrantAdjustOnlyToOwnerAndManager() throws Exception {
		assertThat(((Number) TestPostgres.scalar("SELECT count(*) FROM platform.role_permissions WHERE permission_code = 'attendance.adjust'")).intValue()).isEqualTo(2);
		assertThat(((Number) TestPostgres.scalar("SELECT count(*) FROM platform.role_permissions WHERE permission_code = 'attendance.adjust' AND role_code IN ('OWNER','MANAGER')")).intValue()).isEqualTo(2);
	}

	// ---------- Hỗ trợ ----------

	/** Một lớp ACTIVE có bốn ghi danh: An và Bình có trong danh sách ngày học; Chi bắt đầu sau ngày học; Dũng đã kết thúc trước ngày học. */
	private final class Fixture {

		final String classId;
		final String sessionId;
		final String an;
		final String binh;
		final String late;
		final String expired;

		Fixture() throws Exception {
			classId = activeClass("Toán");
			an = enroll(classId, student("An"), TODAY.minusDays(30));
			binh = enroll(classId, student("Bình"), TODAY.minusDays(30));
			late = enroll(classId, student("Chi"), TODAY.minusDays(1));
			expired = enroll(classId, student("Dũng"), TODAY.minusDays(30));
			assertThat(ownerA.post(classes(a) + "/" + classId + "/enrollments/" + binh + "/end", "{\"effectiveTo\":\"" + SESSION_DATE + "\"}").status()).isEqualTo(200);
			assertThat(ownerA.post(classes(a) + "/" + classId + "/enrollments/" + expired + "/end", "{\"effectiveTo\":\"" + TODAY.minusDays(10) + "\"}").status()).isEqualTo(200);
			sessionId = ownerA.post(sessions(a, classId), session(SESSION_DATE, "18:00", "19:00")).json("$.id");
		}

		String attendance() {
			return AttendanceApiIT.attendance(a, classId, sessionId);
		}

		String complete() {
			return attendanceBase(a, classId, sessionId) + "/complete";
		}

	}

	private Fixture fixture() throws Exception {
		return new Fixture();
	}

	private String ownerUserId() throws Exception {
		return ownerA.get("/api/v1/auth/me").json("$.id");
	}

	private String sessionStatus(Fixture f) throws Exception {
		return ownerA.get(sessions(a, f.classId) + "/" + f.sessionId).json("$.status");
	}

	private static List<Integer> statuses(ExecutorService pool, List<Callable<Integer>> calls) throws Exception {
		List<Integer> results = new ArrayList<>();
		for (Future<Integer> future : pool.invokeAll(calls)) {
			results.add(future.get());
		}
		return results;
	}

	private static String marks(Object... triples) {
		StringBuilder json = new StringBuilder("{\"marks\":[");
		for (int i = 0; i < triples.length; i += 3) {
			if (i > 0) {
				json.append(',');
			}
			json.append(mark(triples[i], triples[i + 1], triples[i + 2]));
		}
		return json.append("]}").toString();
	}

	private static String adjustBody(String reason, String enrollmentId, String status, String note) {
		return "{\"reason\":\"" + reason + "\",\"marks\":[" + mark(enrollmentId, status, note) + "]}";
	}

	private static String mark(Object enrollmentId, Object status, Object note) {
		return "{\"enrollmentId\":\"" + enrollmentId + "\",\"status\":\"" + status + "\"" + (note == null ? "" : ",\"note\":\"" + note + "\"") + "}";
	}

	private static String session(LocalDate date, String start, String end) {
		return "{\"date\":\"" + date + "\",\"startTime\":\"" + start + "\",\"endTime\":\"" + end + "\"}";
	}

	private String activeClass(String name) throws Exception {
		String id = ownerA.post(classes(a), "{\"name\":\"" + name + "\"}").json("$.id");
		assertThat(ownerA.post(classes(a) + "/" + id + "/status", "{\"target\":\"ACTIVE\"}").status()).isEqualTo(200);
		return id;
	}

	private String student(String name) throws Exception {
		return ownerA.post(base(a) + "/students", "{\"fullName\":\"" + name + "\"}").json("$.id");
	}

	private String enroll(String classId, String studentId, LocalDate from) throws Exception {
		Response response = ownerA.post(classes(a) + "/" + classId + "/enrollments", "{\"studentId\":\"" + studentId + "\",\"effectiveFrom\":\"" + from + "\"}");
		assertThat(response.status()).isEqualTo(201);
		return response.json("$.id");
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

	private void assertSqlRejected(String sql) {
		assertThatThrownBy(() -> TestPostgres.execute(sql)).as(sql).isInstanceOf(SQLException.class);
	}

	private int rowCount(String table) throws SQLException {
		return ((Number) TestPostgres.scalar("SELECT count(*) FROM \"" + a.schema() + "\"." + table)).intValue();
	}

	/** Mỗi dòng: actor_user_id, entity_id, old_value, new_value, reason; đọc bằng chính role runtime của tenant. */
	private List<Object[]> auditRows(String action) throws SQLException {
		List<Object[]> rows = new ArrayList<>();
		try (Connection connection = TestPostgres.connect(TestPostgres.TENANT_USER, TestPostgres.TENANT_PW);
				java.sql.PreparedStatement statement = connection.prepareStatement(
						"SELECT actor_user_id, entity_id, old_value, new_value, reason FROM \"" + a.schema() + "\".audit_events WHERE action = ? ORDER BY occurred_at, id")) {
			statement.setString(1, action);
			try (java.sql.ResultSet resultSet = statement.executeQuery()) {
				while (resultSet.next()) {
					rows.add(new Object[] { resultSet.getObject(1), resultSet.getObject(2), resultSet.getString(3), resultSet.getString(4), resultSet.getString(5) });
				}
			}
		}
		return rows;
	}

	private static String base(ProvisionedTenant tenant) {
		return "/api/v1/tenants/" + tenant.id();
	}

	private static String classes(ProvisionedTenant tenant) {
		return base(tenant) + "/classes";
	}

	private static String sessions(ProvisionedTenant tenant, String classId) {
		return classes(tenant) + "/" + classId + "/sessions";
	}

	private static String attendanceBase(ProvisionedTenant tenant, String classId, String sessionId) {
		return sessions(tenant, classId) + "/" + sessionId;
	}

	private static String attendance(ProvisionedTenant tenant, String classId, String sessionId) {
		return attendanceBase(tenant, classId, sessionId) + "/attendance";
	}

}
