package com.classos.management;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.SQLException;
import java.time.LocalDate;
import java.time.ZoneId;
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

/** TASK-029: thẻ QR của học viên và điểm danh bằng cách quét. */
class QrCheckInApiIT extends AbstractTenantIT {

	private static final String PASSWORD = "mat-khau-dung-123";
	private static final LocalDate TODAY = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));
	private static final LocalDate SESSION_DATE = TODAY.minusDays(1);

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
	@DisplayName("Mã thẻ: mỗi học viên có mã 32 ký tự hex riêng, xem được, ảnh QR là SVG; đổi mã thì mã cũ hết hiệu lực và có audit (không ghi mã)")
	void shouldIssueAndRotateCode() throws Exception {
		String an = student("An");
		String binh = student("Bình");
		Response first = ownerA.get(base(a) + "/students/" + an + "/check-in-code");
		assertThat(first.status()).isEqualTo(200);
		String code = first.json("$.code");
		assertThat(code).matches("[0-9a-f]{32}");
		assertThat(first.<String>json("$.payload")).isEqualTo("classos:checkin:" + code);
		assertThat(first.<String>json("$.studentName")).isEqualTo("An");
		assertThat(ownerA.get(base(a) + "/students/" + binh + "/check-in-code").<String>json("$.code")).isNotEqualTo(code);
		assertThat(ownerA.get(base(a) + "/students/" + an + "/check-in-code").<String>json("$.code")).isEqualTo(code);

		Response svg = ownerA.get(base(a) + "/students/" + an + "/check-in-qr.svg");
		assertThat(svg.status()).isEqualTo(200);
		assertThat(svg.body()).contains("<svg");

		Response rotated = ownerA.post(base(a) + "/students/" + an + "/check-in-code/rotate", "{}");
		assertThat(rotated.status()).isEqualTo(200);
		assertThat(rotated.<String>json("$.code")).matches("[0-9a-f]{32}").isNotEqualTo(code);
		assertThat(ownerA.get(base(a) + "/students/" + an + "/check-in-code").<String>json("$.code")).isEqualTo(rotated.<String>json("$.code"));
		assertThat(((Number) TestPostgres.scalar("SELECT count(*) FROM \"" + a.schema() + "\".audit_events WHERE action = 'student.check_in_code_rotated' AND entity_id = '" + an + "'")).intValue()).isEqualTo(1);
		assertThat(((Number) TestPostgres.scalar("SELECT count(*) FROM \"" + a.schema() + "\".audit_events WHERE coalesce(new_value,'') LIKE '%" + rotated.<String>json("$.code") + "%'")).intValue()).isZero();
		assertThat(ownerA.get(base(a) + "/students/" + UUID.randomUUID() + "/check-in-code").status()).isEqualTo(404);
	}

	@Test
	@DisplayName("Quét thẻ: ghi có mặt (hoặc muộn), trả tiến độ; quét lại không ghi đè; nhận cả chuỗi QR đầy đủ; cả hai trạng thái vắng bị từ chối")
	void shouldCheckInByCode() throws Exception {
		Fixture f = fixture();
		Response scan = ownerA.post(f.checkIn(), "{\"code\":\"" + f.anCode + "\"}");
		assertThat(scan.status()).isEqualTo(200);
		assertThat(scan.<String>json("$.studentName")).isEqualTo("An");
		assertThat(scan.<String>json("$.status")).isEqualTo("PRESENT");
		assertThat(scan.<Boolean>json("$.alreadyMarked")).isFalse();
		assertThat(scan.<Integer>json("$.markedCount")).isEqualTo(1);
		assertThat(scan.<Integer>json("$.totalStudents")).isEqualTo(2);

		Response again = ownerA.post(f.checkIn(), "{\"code\":\"classos:checkin:" + f.anCode + "\",\"status\":\"LATE\"}");
		assertThat(again.status()).isEqualTo(200);
		assertThat(again.<Boolean>json("$.alreadyMarked")).isTrue();
		assertThat(again.<String>json("$.status")).isEqualTo("PRESENT");
		assertThat(again.<Integer>json("$.markedCount")).isEqualTo(1);

		Response late = ownerA.post(f.checkIn(), "{\"code\":\"" + f.binhCode + "\",\"status\":\"LATE\"}");
		assertThat(late.<String>json("$.status")).isEqualTo("LATE");
		assertThat(late.<Integer>json("$.markedCount")).isEqualTo(2);
		Response sheet = ownerA.get(f.attendance());
		assertThat(sheet.<Integer>json("$.markedCount")).isEqualTo(2);
		assertThat(sheet.<String>json("$.items[0].markedBy")).isNotBlank();

		String third = student("Chi");
		assertThat(ownerA.post(f.checkIn(), "{\"code\":\"" + ownerA.get(base(a) + "/students/" + third + "/check-in-code").json("$.code") + "\",\"status\":\"ABSENT_EXCUSED\"}").status()).isEqualTo(400);
		assertThat(ownerA.post(f.checkIn(), "{\"code\":\"\"}").status()).isEqualTo(400);
		assertThat(ownerA.post(f.checkIn(), "{}").status()).isEqualTo(400);
	}

	@Test
	@DisplayName("Mã sai, mã cũ sau khi đổi, học viên lưu trữ → 404; học viên chưa ghi danh vào lớp → 409; không ghi gì vào DB")
	void shouldRejectBadCodes() throws Exception {
		Fixture f = fixture();
		assertThat(ownerA.post(f.checkIn(), "{\"code\":\"khong-ton-tai\"}").status()).isEqualTo(404);
		assertThat(ownerA.post(f.checkIn(), "{\"code\":\"" + "0".repeat(32) + "\"}").status()).isEqualTo(404);

		String outsider = student("Người ngoài");
		String outsiderCode = ownerA.get(base(a) + "/students/" + outsider + "/check-in-code").json("$.code");
		assertThat(ownerA.post(f.checkIn(), "{\"code\":\"" + outsiderCode + "\"}").status()).isEqualTo(409);

		ownerA.post(base(a) + "/students/" + f.an + "/check-in-code/rotate", "{}");
		assertThat(ownerA.post(f.checkIn(), "{\"code\":\"" + f.anCode + "\"}").status()).isEqualTo(404);

		TestPostgres.execute("UPDATE \"" + a.schema() + "\".students SET status = 'ARCHIVED' WHERE id = '" + f.binh + "'");
		assertThat(ownerA.post(f.checkIn(), "{\"code\":\"" + f.binhCode + "\"}").status()).isEqualTo(404);
		assertThat(rowCount("attendance")).isZero();
	}

	@Test
	@DisplayName("Buổi không mở: buổi tương lai, đã hủy, đã chốt đều từ chối quét (409)")
	void shouldRefuseWhenSessionNotOpen() throws Exception {
		Fixture f = fixture();
		String future = ownerA.post(sessions(a, f.classId), session(TODAY.plusDays(2))).json("$.id");
		assertThat(ownerA.post(attendanceBase(a, f.classId, future) + "/check-in", "{\"code\":\"" + f.anCode + "\"}").status()).isEqualTo(409);
		String cancelled = ownerA.post(sessions(a, f.classId), session(SESSION_DATE.minusDays(1))).json("$.id");
		ownerA.post(sessions(a, f.classId) + "/" + cancelled + "/cancel", "{}");
		assertThat(ownerA.post(attendanceBase(a, f.classId, cancelled) + "/check-in", "{\"code\":\"" + f.anCode + "\"}").status()).isEqualTo(409);

		ownerA.post(f.checkIn(), "{\"code\":\"" + f.anCode + "\"}");
		ownerA.post(f.checkIn(), "{\"code\":\"" + f.binhCode + "\"}");
		assertThat(ownerA.post(attendanceBase(a, f.classId, f.sessionId) + "/complete", "{}").status()).isEqualTo(200);
		assertThat(ownerA.post(f.checkIn(), "{\"code\":\"" + f.anCode + "\"}").status()).isEqualTo(409);
	}

	@Test
	@DisplayName("Phân quyền: giáo viên chỉ quét ở lớp mình dạy và không xem/đổi được mã thẻ; kế toán không quét; chưa đăng nhập 401; tổ chức khác không quét/xem được dù biết id và mã")
	void shouldEnforcePermissionsAndIsolation() throws Exception {
		Fixture f = fixture();
		grant(a, "gv@example.com", TenantRole.TEACHER);
		grant(a, "kt@example.com", TenantRole.ACCOUNTANT);
		TestHttpClient teacher = loggedIn("gv@example.com");
		assertThat(teacher.post(f.checkIn(), "{\"code\":\"" + f.anCode + "\"}").status()).isEqualTo(404);

		String teacherId = ownerA.post(base(a) + "/teachers", "{\"fullName\":\"Cô Lan\"}").json("$.id");
		String userId = userService.findActiveByIdentifier("gv@example.com").orElseThrow().getId().toString();
		ownerA.put(base(a) + "/members/" + userId + "/teacher", "{\"teacherId\":\"" + teacherId + "\"}");
		ownerA.put(classes(a) + "/" + f.classId + "/teachers/" + teacherId, "{}");
		assertThat(teacher.post(f.checkIn(), "{\"code\":\"" + f.anCode + "\"}").status()).isEqualTo(200);
		assertThat(teacher.get(base(a) + "/students/" + f.an + "/check-in-code").status()).isEqualTo(403);
		assertThat(teacher.post(base(a) + "/students/" + f.an + "/check-in-code/rotate", "{}").status()).isEqualTo(403);

		assertThat(loggedIn("kt@example.com").post(f.checkIn(), "{\"code\":\"" + f.binhCode + "\"}").status()).isEqualTo(403);
		TestHttpClient anonymous = new TestHttpClient(port);
		anonymous.get("/api/v1/auth/csrf");
		assertThat(anonymous.post(f.checkIn(), "{\"code\":\"" + f.binhCode + "\"}").status()).isEqualTo(401);

		TestHttpClient ownerB = loggedIn("chu.b@example.com");
		assertThat(ownerB.post(attendanceBase(b, f.classId, f.sessionId) + "/check-in", "{\"code\":\"" + f.binhCode + "\"}").status()).isEqualTo(404);
		assertThat(ownerB.get(base(b) + "/students/" + f.an + "/check-in-code").status()).isEqualTo(404);
		assertThat(ownerB.get(base(b) + "/students/" + f.an + "/check-in-qr.svg").status()).isEqualTo(404);
		// Mã của tổ chức A không dùng được ở lớp của tổ chức B.
		String classB = ownerB.post(classes(b), "{\"name\":\"B\"}").json("$.id");
		ownerB.post(classes(b) + "/" + classB + "/status", "{\"target\":\"ACTIVE\"}");
		String sessionB = ownerB.post(sessions(b, classB), session(SESSION_DATE)).json("$.id");
		assertThat(ownerB.post(attendanceBase(b, classB, sessionB) + "/check-in", "{\"code\":\"" + f.binhCode + "\"}").status()).isEqualTo(404);
	}

	@Test
	@DisplayName("DB tự bảo vệ: mã phải đúng dạng và duy nhất")
	void shouldEnforceCodeConstraints() throws Exception {
		Fixture f = fixture();
		String table = "\"" + a.schema() + "\".students";
		assertSqlRejected("UPDATE " + table + " SET check_in_code = 'abc' WHERE id = '" + f.an + "'");
		assertSqlRejected("UPDATE " + table + " SET check_in_code = '" + f.binhCode + "' WHERE id = '" + f.an + "'");
		assertSqlRejected("UPDATE " + table + " SET check_in_code = NULL WHERE id = '" + f.an + "'");
	}

	// ---------- Hỗ trợ ----------

	private final class Fixture {

		final String classId;
		final String sessionId;
		final String an;
		final String binh;
		final String anCode;
		final String binhCode;

		Fixture() throws Exception {
			classId = ownerA.post(classes(a), "{\"name\":\"Toán\"}").json("$.id");
			assertThat(ownerA.post(classes(a) + "/" + classId + "/status", "{\"target\":\"ACTIVE\"}").status()).isEqualTo(200);
			an = student("An");
			binh = student("Bình");
			enroll(classId, an);
			enroll(classId, binh);
			anCode = ownerA.get(base(a) + "/students/" + an + "/check-in-code").json("$.code");
			binhCode = ownerA.get(base(a) + "/students/" + binh + "/check-in-code").json("$.code");
			sessionId = ownerA.post(sessions(a, classId), session(SESSION_DATE)).json("$.id");
		}

		String checkIn() {
			return attendanceBase(a, classId, sessionId) + "/check-in";
		}

		String attendance() {
			return attendanceBase(a, classId, sessionId) + "/attendance";
		}

	}

	private Fixture fixture() throws Exception {
		return new Fixture();
	}

	private static String session(LocalDate date) {
		return "{\"date\":\"" + date + "\",\"startTime\":\"18:00\",\"endTime\":\"19:00\"}";
	}

	private String student(String name) throws Exception {
		return ownerA.post(base(a) + "/students", "{\"fullName\":\"" + name + "\"}").json("$.id");
	}

	private void enroll(String classId, String studentId) throws Exception {
		Response response = ownerA.post(classes(a) + "/" + classId + "/enrollments",
				"{\"studentId\":\"" + studentId + "\",\"effectiveFrom\":\"" + TODAY.minusDays(30) + "\"}");
		assertThat(response.status()).isEqualTo(201);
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

}
