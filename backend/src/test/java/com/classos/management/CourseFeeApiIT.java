package com.classos.management;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.SQLException;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;

import com.classos.support.AbstractTenantIT;
import com.classos.support.TestHttpClient;
import com.classos.support.TestHttpClient.Response;
import com.classos.support.TestPostgres;

/** TASK-031: học phí trọn khóa (COURSE) và gói/combo N buổi (PACKAGE) đi hết đường: tạo chính sách, gán, tính hóa đơn, cảnh báo học vượt gói. */
class CourseFeeApiIT extends AbstractTenantIT {

	private static final String PASSWORD = "mat-khau-dung-123";
	private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
	private static final YearMonth PERIOD = YearMonth.now(ZONE).minusMonths(1);

	@Value("${local.server.port}")
	private int port;

	private ProvisionedTenant a;
	private TestHttpClient owner;

	@BeforeEach
	void setUp() throws Exception {
		TestPostgres.clearIdentity();
		TestPostgres.clearTenants();
		a = provisionTenant("to-chuc-a", "chu.a@example.com");
		owner = new TestHttpClient(port);
		owner.get("/api/v1/auth/csrf");
		assertThat(owner.post("/api/v1/auth/login", "{\"identifier\":\"chu.a@example.com\",\"password\":\"" + PASSWORD + "\"}").status()).isEqualTo(200);
	}

	@Test
	@DisplayName("Tạo chính sách: COURSE không có số buổi, PACKAGE bắt buộc 1-500 buổi; loại khác mà gửi số buổi thì 400; trả về sessionsCount")
	void shouldValidateCourseAndPackagePolicies() throws Exception {
		Response course = owner.post(policies(), "{\"name\":\"Luyện thi trọn khóa\",\"type\":\"COURSE\",\"amount\":\"3000000\"}");
		assertThat(course.status()).isEqualTo(201);
		assertThat(course.<String>json("$.type")).isEqualTo("COURSE");
		assertThat((Object) course.json("$.sessionsCount")).isNull();
		Response pack = owner.post(policies(), "{\"name\":\"Gói 12 buổi\",\"type\":\"PACKAGE\",\"amount\":\"2400000\",\"sessionsCount\":12}");
		assertThat(pack.status()).isEqualTo(201);
		assertThat(pack.<Integer>json("$.sessionsCount")).isEqualTo(12);
		assertThat(owner.get(policies() + "/" + pack.json("$.id")).<Integer>json("$.sessionsCount")).isEqualTo(12);

		assertThat(owner.post(policies(), "{\"name\":\"Gói thiếu số buổi\",\"type\":\"PACKAGE\",\"amount\":\"2400000\"}").status()).isEqualTo(400);
		assertThat(owner.post(policies(), "{\"name\":\"Gói 0\",\"type\":\"PACKAGE\",\"amount\":\"2400000\",\"sessionsCount\":0}").status()).isEqualTo(400);
		assertThat(owner.post(policies(), "{\"name\":\"Gói 501\",\"type\":\"PACKAGE\",\"amount\":\"2400000\",\"sessionsCount\":501}").status()).isEqualTo(400);
		assertThat(owner.post(policies(), "{\"name\":\"Khóa có buổi\",\"type\":\"COURSE\",\"amount\":\"3000000\",\"sessionsCount\":5}").status()).isEqualTo(400);
		assertThat(owner.post(policies(), "{\"name\":\"Theo buổi có số buổi\",\"type\":\"PER_SESSION\",\"amount\":\"150000\",\"sessionsCount\":5}").status()).isEqualTo(400);
		assertThat(owner.post(policies(), "{\"name\":\"Loại lạ\",\"type\":\"COMBO\",\"amount\":\"150000\"}").status()).isEqualTo(400);
	}

	@Test
	@DisplayName("Trọn khóa: hóa đơn kỳ bắt đầu có đúng một dòng COURSE_FEE, các buổi học không tính thêm; kỳ sau không có dòng nào (409 NOTHING_TO_BILL)")
	void shouldBillCourseOnce() throws Exception {
		String classId = activeClass("Luyện thi");
		String policy = owner.post(policies(), "{\"name\":\"Trọn khóa\",\"type\":\"COURSE\",\"amount\":\"3000000\"}").json("$.id");
		String student = student("An");
		String enrollment = enroll(classId, student, PERIOD.atDay(1));
		assign(classId, enrollment, policy, PERIOD.atDay(3));
		closedSession(classId, PERIOD.atDay(5), enrollment, "PRESENT");
		closedSession(classId, PERIOD.atDay(12), enrollment, "LATE");

		Response draft = owner.post(base() + "/invoices/drafts", "{\"studentId\":\"" + student + "\",\"period\":\"" + PERIOD + "\"}");
		assertThat(draft.status()).isEqualTo(201);
		assertThat(draft.<List<String>>json("$.items[*].type")).containsExactly("COURSE_FEE");
		assertThat(draft.<String>json("$.items[0].description")).isEqualTo("Luyện thi — học phí trọn khóa");
		assertThat(draft.<Object>json("$.total")).isEqualTo("3000000");
		assertThat(draft.<List<Object>>json("$.warnings")).isEmpty();
		assertThat(owner.post(base() + "/invoices/" + draft.json("$.id") + "/issue", "{\"version\":" + draft.<Integer>json("$.version") + "}").status()).isEqualTo(200);

		// Kỳ kế tiếp: trọn khóa đã thu, buổi học không tính thêm → không có gì để lập.
		YearMonth next = PERIOD.plusMonths(1);
		closedSession(classId, LocalDate.now(ZONE).minusDays(1), enrollment, "PRESENT");
		Response nothing = owner.post(base() + "/invoices/drafts", "{\"studentId\":\"" + student + "\",\"period\":\"" + next + "\"}");
		assertThat(nothing.status()).isEqualTo(409);
		assertThat(nothing.<String>json("$.code")).isEqualTo("NOTHING_TO_BILL");
	}

	@Test
	@DisplayName("Gói 2 buổi: một dòng PACKAGE_FEE; học 3 buổi thì cảnh báo vượt 1 buổi (không tự tính tiền), phát hành phải xác nhận cảnh báo")
	void shouldBillPackageAndWarnWhenExceeded() throws Exception {
		String classId = activeClass("IELTS");
		String policy = owner.post(policies(), "{\"name\":\"Gói 2 buổi\",\"type\":\"PACKAGE\",\"amount\":\"400000\",\"sessionsCount\":2}").json("$.id");
		String student = student("Bình");
		String enrollment = enroll(classId, student, PERIOD.atDay(1));
		assign(classId, enrollment, policy, PERIOD.atDay(1));
		closedSession(classId, PERIOD.atDay(4), enrollment, "PRESENT");
		closedSession(classId, PERIOD.atDay(11), enrollment, "PRESENT");
		closedSession(classId, PERIOD.atDay(18), enrollment, "ABSENT_UNEXCUSED");
		closedSession(classId, PERIOD.atDay(20), enrollment, "ABSENT_EXCUSED");

		Response draft = owner.post(base() + "/invoices/drafts", "{\"studentId\":\"" + student + "\",\"period\":\"" + PERIOD + "\"}");
		assertThat(draft.status()).isEqualTo(201);
		assertThat(draft.<List<String>>json("$.items[*].type")).containsExactly("PACKAGE_FEE");
		assertThat(draft.<String>json("$.items[0].description")).isEqualTo("IELTS — gói 2 buổi");
		assertThat(draft.<Object>json("$.total")).isEqualTo("400000");
		assertThat(draft.<List<String>>json("$.warnings[*].code")).containsExactly("PACKAGE_SESSIONS_EXCEEDED");
		assertThat(draft.<Integer>json("$.warnings[0].count")).isEqualTo(1);

		String issue = base() + "/invoices/" + draft.json("$.id") + "/issue";
		assertThat(owner.post(issue, "{\"version\":" + draft.<Integer>json("$.version") + "}").status()).isEqualTo(409);
		assertThat(owner.post(issue, "{\"version\":" + draft.<Integer>json("$.version") + ",\"acceptWarnings\":true}").status()).isEqualTo(200);
	}

	@Test
	@DisplayName("DB tự bảo vệ: PACKAGE phải có số buổi, loại khác không có; số buổi và loại không đổi được; dòng hóa đơn chỉ nhận bốn loại")
	void shouldEnforceInDatabase() throws Exception {
		String id = owner.post(policies(), "{\"name\":\"Gói\",\"type\":\"PACKAGE\",\"amount\":\"400000\",\"sessionsCount\":4}").json("$.id");
		String schema = "\"" + a.schema() + "\"";
		assertSqlRejected("UPDATE " + schema + ".fee_policies SET sessions_count = 5 WHERE id = '" + id + "'");
		assertSqlRejected("UPDATE " + schema + ".fee_policies SET sessions_count = NULL WHERE id = '" + id + "'");
		assertSqlRejected("UPDATE " + schema + ".fee_policies SET type = 'COURSE' WHERE id = '" + id + "'");
		String insert = "INSERT INTO " + schema + ".fee_policies (name, type, amount, sessions_count) VALUES ('x', '%s', 1000, %s)";
		assertSqlRejected(String.format(insert, "PACKAGE", "NULL"));
		assertSqlRejected(String.format(insert, "PACKAGE", "501"));
		assertSqlRejected(String.format(insert, "COURSE", "3"));
		assertSqlRejected(String.format(insert, "MONTHLY", "3"));
		assertSqlRejected(String.format(insert, "COMBO", "NULL"));
		TestPostgres.execute(String.format(insert, "COURSE", "NULL"));
	}

	// ---------- Hỗ trợ ----------

	private void assertSqlRejected(String sql) {
		assertThatThrownBy(() -> TestPostgres.execute(sql)).as(sql).isInstanceOf(SQLException.class);
	}

	private String base() {
		return "/api/v1/tenants/" + a.id();
	}

	private String policies() {
		return base() + "/fee-policies";
	}

	private String activeClass(String name) throws Exception {
		String id = owner.post(base() + "/classes", "{\"name\":\"" + name + "\"}").json("$.id");
		assertThat(owner.post(base() + "/classes/" + id + "/status", "{\"target\":\"ACTIVE\"}").status()).isEqualTo(200);
		return id;
	}

	private String student(String name) throws Exception {
		return owner.post(base() + "/students", "{\"fullName\":\"" + name + "\"}").json("$.id");
	}

	private String enroll(String classId, String studentId, LocalDate from) throws Exception {
		Response response = owner.post(base() + "/classes/" + classId + "/enrollments", "{\"studentId\":\"" + studentId + "\",\"effectiveFrom\":\"" + from + "\"}");
		assertThat(response.status()).isEqualTo(201);
		return response.json("$.id");
	}

	private void assign(String classId, String enrollmentId, String policyId, LocalDate from) throws Exception {
		assertThat(owner.post(base() + "/classes/" + classId + "/enrollments/" + enrollmentId + "/fee-policies",
				"{\"feePolicyId\":\"" + policyId + "\",\"effectiveFrom\":\"" + from + "\"}").status()).isEqualTo(201);
	}

	private void closedSession(String classId, LocalDate date, String enrollmentId, String status) throws Exception {
		String sessionId = owner.post(base() + "/classes/" + classId + "/sessions", "{\"date\":\"" + date + "\",\"startTime\":\"18:00\",\"endTime\":\"19:00\"}").json("$.id");
		String url = base() + "/classes/" + classId + "/sessions/" + sessionId;
		assertThat(owner.put(url + "/attendance", "{\"marks\":[{\"enrollmentId\":\"" + enrollmentId + "\",\"status\":\"" + status + "\"}]}").status()).isEqualTo(200);
		assertThat(owner.post(url + "/complete", "{}").status()).isEqualTo(200);
	}

}
