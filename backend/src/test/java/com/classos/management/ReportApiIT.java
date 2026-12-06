package com.classos.management;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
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

/** TASK-023: báo cáo công nợ, thu tiền theo tháng, chuyên cần; xuất CSV có phân quyền, audit và không lộ tenant khác. */
class ReportApiIT extends AbstractTenantIT {

	private static final String PASSWORD = "mat-khau-dung-123";
	private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
	private static final LocalDate TODAY = LocalDate.now(ZONE);
	private static final YearMonth PERIOD = YearMonth.now(ZONE).minusMonths(1);
	private static final YearMonth OLD = PERIOD.minusMonths(1);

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
	@DisplayName("Công nợ: gộp theo học viên (hóa đơn đã phát hành còn nợ), nhiều nợ nhất trước, tổng cả bộ lọc, lọc theo kỳ/học viên; cập nhật theo thu tiền")
	void shouldReportReceivables() throws Exception {
		Fixture f = fixture();
		Response all = ownerA.get(reports() + "/receivables");
		assertThat(all.status()).isEqualTo(200);
		assertThat(all.<List<String>>json("$.items[*].studentName")).containsExactly("An", "Bình");
		assertThat(all.<List<Object>>json("$.items[*].outstandingTotal")).containsExactly("600000", "300000");
		assertThat(all.<List<Integer>>json("$.items[*].invoiceCount")).containsExactly(2, 1);
		assertThat(all.<String>json("$.items[0].oldestPeriod")).isEqualTo(OLD.toString());
		assertThat(all.<Object>json("$.totals.outstandingTotal")).isEqualTo("900000");
		assertThat(all.<Object>json("$.totals.payableTotal")).isEqualTo("900000");
		assertThat(all.<Object>json("$.totals.paidTotal")).isEqualTo("0");
		assertThat(all.<Integer>json("$.totals.studentCount")).isEqualTo(2);

		assertThat(pay(f.an, "100000", null, "CASH", "rep-key-1").status()).isEqualTo(201);
		Response afterPay = ownerA.get(reports() + "/receivables");
		assertThat(afterPay.<List<Object>>json("$.items[*].outstandingTotal")).containsExactly("500000", "300000");
		assertThat(afterPay.<Object>json("$.totals.paidTotal")).isEqualTo("100000");

		Response onlyPeriod = ownerA.get(reports() + "/receivables?periodFrom=" + PERIOD + "&periodTo=" + PERIOD);
		assertThat(onlyPeriod.<List<Object>>json("$.items[*].outstandingTotal")).containsExactly("300000", "300000");
		assertThat(ownerA.get(reports() + "/receivables?studentId=" + f.binh).<List<String>>json("$.items[*].studentName")).containsExactly("Bình");
		assertThat(ownerA.get(reports() + "/receivables?size=1&page=1").<List<String>>json("$.items[*].studentName")).containsExactly("Bình");
		assertThat(ownerA.get(reports() + "/receivables?size=1").<Integer>json("$.totalItems")).isEqualTo(2);
		assertThat(ownerA.get(reports() + "/receivables?size=1").<Object>json("$.totals.outstandingTotal")).isEqualTo("800000");

		// Thu đủ thì rời khỏi báo cáo công nợ.
		assertThat(pay(f.binh, "300000", null, "CASH", "rep-key-2").status()).isEqualTo(201);
		assertThat(ownerA.get(reports() + "/receivables").<List<String>>json("$.items[*].studentName")).containsExactly("An");
		assertThat(ownerA.get(reports() + "/receivables?periodFrom=2026-13").status()).isEqualTo(400);
		assertThat(ownerA.get(reports() + "/receivables?periodFrom=" + PERIOD + "&periodTo=" + OLD).status()).isEqualTo(400);
		assertThat(ownerA.get(reports() + "/receivables?size=101").status()).isEqualTo(400);
	}

	@Test
	@DisplayName("Thu tiền theo tháng: tách tiền mặt/chuyển khoản theo ngày thu, loại phiếu đã hủy, có dòng tổng; khoảng ngày bắt buộc và tối đa 366 ngày")
	void shouldReportCollections() throws Exception {
		Fixture f = fixture();
		pay(f.an, "100000", PERIOD.atDay(20), "CASH", "col-key-1");
		pay(f.an, "50000", OLD.atDay(25), "BANK_TRANSFER", "col-key-2");
		pay(f.binh, "30000", PERIOD.atDay(21), "BANK_TRANSFER", "col-key-3");
		String voided = pay(f.binh, "999", PERIOD.atDay(22), "CASH", "col-key-4").json("$.id");
		ownerA.post(base(a) + "/payments/" + voided + "/void", "{\"reason\":\"Nhầm\"}");

		Response report = ownerA.get(reports() + "/collections?from=" + OLD.atDay(1) + "&to=" + TODAY);
		assertThat(report.status()).isEqualTo(200);
		assertThat(report.<List<String>>json("$.items[*].month")).containsExactly(OLD.toString(), PERIOD.toString());
		assertThat(report.<List<Object>>json("$.items[*].bankTransferAmount")).containsExactly("50000", "30000");
		assertThat(report.<List<Object>>json("$.items[*].cashAmount")).containsExactly("0", "100000");
		assertThat(report.<List<Object>>json("$.items[*].totalAmount")).containsExactly("50000", "130000");
		assertThat(report.<List<Integer>>json("$.items[*].paymentCount")).containsExactly(1, 2);
		assertThat(report.<Object>json("$.totals.totalAmount")).isEqualTo("180000");
		assertThat(report.<Integer>json("$.totals.paymentCount")).isEqualTo(3);
		assertThat(ownerA.get(reports() + "/collections?from=" + PERIOD.atDay(1) + "&to=" + PERIOD.atDay(10)).<List<Object>>json("$.items")).isEmpty();

		assertThat(ownerA.get(reports() + "/collections").status()).isEqualTo(400);
		assertThat(ownerA.get(reports() + "/collections?from=" + TODAY).status()).isEqualTo(400);
		assertThat(ownerA.get(reports() + "/collections?from=" + TODAY + "&to=" + TODAY.minusDays(1)).status()).isEqualTo(400);
		assertThat(ownerA.get(reports() + "/collections?from=" + TODAY.minusDays(366) + "&to=" + TODAY).status()).isEqualTo(400);
		assertThat(ownerA.get(reports() + "/collections?from=" + TODAY.minusDays(365) + "&to=" + TODAY).status()).isEqualTo(200);
	}

	@Test
	@DisplayName("Chuyên cần: đếm theo lớp và học viên từ buổi đã chốt trong khoảng ngày; lọc theo lớp/học viên; khoảng ngày bắt buộc")
	void shouldReportAttendance() throws Exception {
		Fixture f = fixture();
		Response report = ownerA.get(reports() + "/attendance?from=" + OLD.atDay(1) + "&to=" + TODAY);
		assertThat(report.status()).isEqualTo(200);
		assertThat(report.<List<String>>json("$.items[*].studentName")).containsExactly("An", "Bình");
		assertThat(report.<List<Integer>>json("$.items[*].present")).containsExactly(3, 2);
		assertThat(report.<List<Integer>>json("$.items[*].late")).containsExactly(1, 0);
		assertThat(report.<List<Integer>>json("$.items[*].total")).containsExactly(4, 2);
		assertThat(report.<Integer>json("$.totalItems")).isEqualTo(2);

		Response onlyPeriod = ownerA.get(reports() + "/attendance?from=" + PERIOD.atDay(1) + "&to=" + PERIOD.atEndOfMonth() + "&studentId=" + f.an);
		assertThat(onlyPeriod.<List<Integer>>json("$.items[*].present")).containsExactly(1);
		assertThat(onlyPeriod.<List<Integer>>json("$.items[*].late")).containsExactly(1);
		assertThat(ownerA.get(reports() + "/attendance?from=" + OLD.atDay(1) + "&to=" + TODAY + "&classId=" + f.classId).<Integer>json("$.totalItems")).isEqualTo(2);
		assertThat(ownerA.get(reports() + "/attendance?from=" + OLD.atDay(1) + "&to=" + TODAY + "&classId=" + UUID.randomUUID()).<Integer>json("$.totalItems")).isZero();
		assertThat(ownerA.get(reports() + "/attendance").status()).isEqualTo(400);
		assertThat(ownerA.get(reports() + "/attendance?from=" + TODAY.minusDays(400) + "&to=" + TODAY).status()).isEqualTo(400);
	}

	@Test
	@DisplayName("Xuất CSV: UTF-8 có BOM, tiêu đề tiếng Việt, đúng dữ liệu, tải về (attachment, no-store) và ghi audit mỗi lần xuất")
	void shouldExportCsv() throws Exception {
		Fixture f = fixture();
		pay(f.an, "100000", PERIOD.atDay(20), "CASH", "csv-key-1");

		Response receivables = ownerA.get(reports() + "/receivables.csv");
		assertThat(receivables.status()).isEqualTo(200);
		assertThat(receivables.contentType()).startsWith("text/csv");
		assertThat(receivables.headers().firstValue("Content-Disposition").orElse("")).contains("attachment").contains("cong-no.csv");
		assertThat(receivables.headers().firstValue("Cache-Control").orElse("")).contains("no-store");
		String body = receivables.body();
		assertThat(body).startsWith("﻿");
		String[] lines = body.substring(1).split("\r\n");
		assertThat(lines[0]).isEqualTo("Học viên,Số hóa đơn,Kỳ cũ nhất,Phải thu (VND),Đã thu (VND),Còn nợ (VND)");
		assertThat(lines[1]).isEqualTo("An,2," + OLD + ",600000,100000,500000");
		assertThat(lines[2]).isEqualTo("Bình,1," + PERIOD + ",300000,0,300000");

		Response collections = ownerA.get(reports() + "/collections.csv?from=" + PERIOD.atDay(1) + "&to=" + TODAY);
		String[] collectionLines = collections.body().substring(1).split("\r\n");
		assertThat(collectionLines[0]).isEqualTo("Tháng,Số phiếu thu,Tiền mặt (VND),Chuyển khoản (VND),Tổng thu (VND)");
		assertThat(collectionLines[1]).isEqualTo(PERIOD + ",1,100000,0,100000");
		assertThat(collectionLines[2]).isEqualTo("Tổng,1,100000,0,100000");

		Response attendance = ownerA.get(reports() + "/attendance.csv?from=" + OLD.atDay(1) + "&to=" + TODAY);
		String[] attendanceLines = attendance.body().substring(1).split("\r\n");
		assertThat(attendanceLines[0]).isEqualTo("Lớp,Học viên,Có mặt,Đi muộn,Vắng có phép,Vắng không phép,Tổng buổi");
		assertThat(attendanceLines[1]).isEqualTo("Toán,An,3,1,0,0,4");
		assertThat(attendanceLines[2]).isEqualTo("Toán,Bình,2,0,0,0,2");

		assertThat(ownerA.get(reports() + "/collections.csv").status()).isEqualTo(400);
		assertThat(auditActions().stream().filter("report.exported"::equals).count()).isEqualTo(3);
	}

	@Test
	@DisplayName("Quyền: chủ, quản lý, kế toán xem được báo cáo; giáo viên không có report.read; chưa đăng nhập 401")
	void shouldEnforceRoles() throws Exception {
		fixture();
		grant(a, "kt@example.com", TenantRole.ACCOUNTANT);
		grant(a, "ql@example.com", TenantRole.MANAGER);
		grant(a, "gv@example.com", TenantRole.TEACHER);
		String range = "?from=" + OLD.atDay(1) + "&to=" + TODAY;
		for (String email : List.of("kt@example.com", "ql@example.com")) {
			TestHttpClient client = loggedIn(email);
			assertThat(client.get(reports() + "/receivables").status()).as(email).isEqualTo(200);
			assertThat(client.get(reports() + "/receivables.csv").status()).as(email).isEqualTo(200);
			assertThat(client.get(reports() + "/collections" + range).status()).as(email).isEqualTo(200);
			assertThat(client.get(reports() + "/attendance" + range).status()).as(email).isEqualTo(200);
		}
		TestHttpClient teacher = loggedIn("gv@example.com");
		assertThat(teacher.get(reports() + "/receivables").status()).isEqualTo(403);
		assertThat(teacher.get(reports() + "/receivables.csv").status()).isEqualTo(403);
		assertThat(teacher.get(reports() + "/collections" + range).status()).isEqualTo(403);
		assertThat(teacher.get(reports() + "/attendance" + range).status()).isEqualTo(403);
		assertThat(new TestHttpClient(port).get(reports() + "/receivables").status()).isEqualTo(401);
	}

	@Test
	@DisplayName("Cách ly tenant: báo cáo của tổ chức B không chứa dữ liệu của A; người của A không đọc báo cáo của B")
	void shouldIsolateTenants() throws Exception {
		fixture();
		TestHttpClient ownerB = loggedIn("chu.b@example.com");
		String bReports = "/api/v1/tenants/" + b.id() + "/reports";
		assertThat(ownerB.get(bReports + "/receivables").<Integer>json("$.totalItems")).isZero();
		assertThat(ownerB.get(bReports + "/receivables").<Object>json("$.totals.outstandingTotal")).isEqualTo("0");
		assertThat(ownerB.get(bReports + "/collections?from=" + OLD.atDay(1) + "&to=" + TODAY).<List<Object>>json("$.items")).isEmpty();
		assertThat(ownerB.get(bReports + "/attendance?from=" + OLD.atDay(1) + "&to=" + TODAY).<Integer>json("$.totalItems")).isZero();
		assertThat(ownerB.get(bReports + "/receivables.csv").body()).doesNotContain("An");
		assertThat(ownerA.get(bReports + "/receivables").status()).isEqualTo(404);
		assertThat(ownerA.get(reports() + "/receivables").<Integer>json("$.totalItems")).isEqualTo(2);
	}

	// ---------- Hỗ trợ ----------

	/** An: hai hóa đơn (kỳ trước nữa 300k, kỳ trước 300k); Bình: một hóa đơn kỳ trước 300k; tất cả đã phát hành, chưa thu. */
	private final class Fixture {

		final String classId;
		final String an;
		final String binh;

		Fixture() throws Exception {
			classId = activeClass("Toán");
			String policyId = ownerA.post(base(a) + "/fee-policies", "{\"name\":\"Theo buổi 150k\",\"type\":\"PER_SESSION\",\"amount\":\"150000\"}").json("$.id");
			an = student("An");
			binh = student("Bình");
			String anEnrollment = enroll(classId, an, OLD.atDay(1));
			String binhEnrollment = enroll(classId, binh, PERIOD.atDay(1));
			assign(anEnrollment, policyId, OLD.atDay(1));
			assign(binhEnrollment, policyId, PERIOD.atDay(1));
			closedSession(OLD.atDay(10), mark(anEnrollment, "PRESENT"));
			closedSession(OLD.atDay(20), mark(anEnrollment, "PRESENT"));
			closedSession(PERIOD.atDay(5), mark(anEnrollment, "PRESENT"), mark(binhEnrollment, "PRESENT"));
			closedSession(PERIOD.atDay(12), mark(anEnrollment, "LATE"), mark(binhEnrollment, "PRESENT"));
			issue(an, OLD);
			issue(an, PERIOD);
			issue(binh, PERIOD);
		}

		private void assign(String enrollmentId, String policyId, LocalDate from) throws Exception {
			assertThat(ownerA.post(classes() + "/" + classId + "/enrollments/" + enrollmentId + "/fee-policies",
					"{\"feePolicyId\":\"" + policyId + "\",\"effectiveFrom\":\"" + from + "\"}").status()).isEqualTo(201);
		}

		private void closedSession(LocalDate date, String... marks) throws Exception {
			String sessionId = ownerA.post(classes() + "/" + classId + "/sessions", "{\"date\":\"" + date + "\",\"startTime\":\"18:00\",\"endTime\":\"19:00\"}").json("$.id");
			String url = classes() + "/" + classId + "/sessions/" + sessionId;
			assertThat(ownerA.put(url + "/attendance", "{\"marks\":[" + String.join(",", marks) + "]}").status()).isEqualTo(200);
			assertThat(ownerA.post(url + "/complete", "{}").status()).isEqualTo(200);
		}

	}

	private Fixture fixture() throws Exception {
		return new Fixture();
	}

	private Response pay(String studentId, String amount, LocalDate receivedOn, String method, String key) throws Exception {
		String body = "{\"studentId\":\"" + studentId + "\",\"amount\":\"" + amount + "\",\"method\":\"" + method + "\""
				+ (receivedOn == null ? "" : ",\"receivedOn\":\"" + receivedOn + "\"") + "}";
		return ownerA.postWithHeader(base(a) + "/payments", body, "Idempotency-Key", key);
	}

	private void issue(String studentId, YearMonth period) throws Exception {
		Response draft = ownerA.post(base(a) + "/invoices/drafts", "{\"studentId\":\"" + studentId + "\",\"period\":\"" + period + "\"}");
		assertThat(draft.status()).isEqualTo(201);
		assertThat(ownerA.post(base(a) + "/invoices/" + draft.json("$.id") + "/issue", "{\"version\":" + draft.<Integer>json("$.version") + "}").status()).isEqualTo(200);
	}

	private static String mark(String enrollmentId, String status) {
		return "{\"enrollmentId\":\"" + enrollmentId + "\",\"status\":\"" + status + "\"}";
	}

	private String activeClass(String name) throws Exception {
		String id = ownerA.post(classes(), "{\"name\":\"" + name + "\"}").json("$.id");
		assertThat(ownerA.post(classes() + "/" + id + "/status", "{\"target\":\"ACTIVE\"}").status()).isEqualTo(200);
		return id;
	}

	private String student(String name) throws Exception {
		return ownerA.post(base(a) + "/students", "{\"fullName\":\"" + name + "\"}").json("$.id");
	}

	private String enroll(String classId, String studentId, LocalDate from) throws Exception {
		Response response = ownerA.post(classes() + "/" + classId + "/enrollments", "{\"studentId\":\"" + studentId + "\",\"effectiveFrom\":\"" + from + "\"}");
		assertThat(response.status()).isEqualTo(201);
		return response.json("$.id");
	}

	private List<String> auditActions() throws SQLException {
		List<String> actions = new ArrayList<>();
		try (Connection connection = TestPostgres.connect(TestPostgres.TENANT_USER, TestPostgres.TENANT_PW);
				java.sql.Statement statement = connection.createStatement();
				java.sql.ResultSet resultSet = statement.executeQuery("SELECT action FROM \"" + a.schema() + "\".audit_events ORDER BY occurred_at, id")) {
			while (resultSet.next()) {
				actions.add(resultSet.getString(1));
			}
		}
		return actions;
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

	private String classes() {
		return base(a) + "/classes";
	}

	private String reports() {
		return base(a) + "/reports";
	}

}
