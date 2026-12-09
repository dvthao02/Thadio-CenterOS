package com.classos;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;

import com.classos.identity.account.UserService;
import com.classos.platform.provisioning.TenantProvisioningService;
import com.classos.support.AbstractIntegrationTest;
import com.classos.support.RbacFixtures;
import com.classos.support.TestHttpClient;
import com.classos.support.TestHttpClient.Response;
import com.classos.support.TestPostgres;

/**
 * TASK-027 (phần backend): một hành trình pilot liền mạch qua HTTP thật, đi hết quy trình A → B → C của AGENTS.md §5 với ba loại người dùng
 * (quản trị platform, nhân sự trung tâm, phụ huynh). Các test đơn lẻ đã phủ từng quy tắc; test này chứng minh các mảnh khớp nhau
 * khi nối liền: đăng ký tổ chức → lớp/học viên/ghi danh → điểm danh (QR + thủ công) → học phí → hóa đơn → thu tiền từng phần (VietQR) →
 * phụ huynh tra cứu, kèm kiểm tra cách ly (tổ chức khác, giáo viên không xem tài chính, phụ huynh không vào cổng quản lý).
 */
class PilotJourneyIT extends AbstractIntegrationTest {

	private static final String PASSWORD = "mat-khau-dung-123";
	private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
	private static final YearMonth PERIOD = YearMonth.now(ZONE).minusMonths(1);

	@Value("${local.server.port}")
	private int port;

	@Autowired
	private UserService userService;

	@Autowired
	private TenantProvisioningService provisioning;

	@BeforeEach
	void setUp() throws Exception {
		TestPostgres.clearIdentity();
		TestPostgres.clearTenants();
	}

	@Test
	@DisplayName("Hành trình pilot: đăng ký tổ chức → điểm danh QR → hóa đơn → thu tiền từng phần bằng VietQR → phụ huynh tra cứu")
	void shouldRunWholePilotJourney() throws Exception {
		// ---------- Quy trình A: platform admin đăng ký tổ chức, worker tạo schema, chủ tổ chức vào được ----------
		UUID adminId = userService.createUser("admin@example.com", null, "Quản trị ClassOS", PASSWORD).getId();
		RbacFixtures.grantPlatformAdmin(adminId);
		userService.createUser("chu.lan@example.com", null, "Cô Lan", PASSWORD);
		TestHttpClient admin = loggedIn("admin@example.com");

		Response created = admin.post("/api/v1/platform/tenants",
				"{\"slug\":\"lop-co-lan\",\"name\":\"Lớp cô Lan\",\"ownerIdentifier\":\"chu.lan@example.com\",\"useExistingAccount\":true}");
		assertThat(created.status()).isEqualTo(201);
		String tenantId = created.json("$.id");
		assertThat(provisioning.processNext()).isTrue();
		assertThat(admin.get("/api/v1/platform/tenants/" + tenantId).<String>json("$.status")).isEqualTo("ACTIVE");

		TestHttpClient owner = loggedIn("chu.lan@example.com");
		String base = "/api/v1/tenants/" + tenantId;
		Response plan = owner.get(base + "/subscription");
		assertThat(plan.<String>json("$.state")).isEqualTo("TRIAL");
		assertThat(plan.<Integer>json("$.daysLeft")).isEqualTo(30);

		assertThat(owner.put(base + "/settings/bank-account",
				"{\"bankBin\":\"970422\",\"bankName\":\"MB\",\"accountNumber\":\"0123456789\",\"accountName\":\"NGUYEN THI LAN\"}").status()).isEqualTo(200);

		// ---------- Quy trình B: lớp, giáo viên, học viên, ghi danh, điểm danh ----------
		String classId = owner.post(base + "/classes", "{\"name\":\"Toán 9\",\"subject\":\"Toán\"}").json("$.id");
		assertThat(owner.post(base + "/classes/" + classId + "/status", "{\"target\":\"ACTIVE\"}").status()).isEqualTo(200);
		String policy = owner.post(base + "/fee-policies", "{\"name\":\"150k mỗi buổi\",\"type\":\"PER_SESSION\",\"amount\":\"150000\"}").json("$.id");

		String teacherRecord = owner.post(base + "/teachers", "{\"fullName\":\"Thầy Minh\"}").json("$.id");
		userService.createUser("thay.minh@example.com", null, "Thầy Minh", PASSWORD);
		Response member = owner.post(base + "/members", "{\"identifier\":\"thay.minh@example.com\",\"roles\":[\"TEACHER\"]}");
		assertThat(member.status()).isEqualTo(201);
		String teacherUser = member.json("$.userId");
		assertThat(owner.put(base + "/members/" + teacherUser + "/teacher", "{\"teacherId\":\"" + teacherRecord + "\"}").status()).isEqualTo(200);
		assertThat(owner.put(base + "/classes/" + classId + "/teachers/" + teacherRecord, "{}").status()).isEqualTo(200);

		String an = owner.post(base + "/students", "{\"fullName\":\"An\"}").json("$.id");
		String binh = owner.post(base + "/students", "{\"fullName\":\"Bình\"}").json("$.id");
		String anEnrollment = enroll(owner, base, classId, an, policy);
		String binhEnrollment = enroll(owner, base, classId, binh, policy);

		// Buổi 1: giáo viên quét thẻ QR của hai em. Quét lại không ghi đè.
		String session1 = owner.post(base + "/classes/" + classId + "/sessions", sessionBody(PERIOD.atDay(5))).json("$.id");
		TestHttpClient teacher = loggedIn("thay.minh@example.com");
		String checkIn = base + "/classes/" + classId + "/sessions/" + session1 + "/check-in";
		for (String studentId : List.of(an, binh)) {
			String code = owner.get(base + "/students/" + studentId + "/check-in-code").json("$.code");
			Response scan = teacher.post(checkIn, "{\"code\":\"" + code + "\"}");
			assertThat(scan.status()).isEqualTo(200);
			assertThat(scan.<String>json("$.status")).isEqualTo("PRESENT");
			assertThat(scan.<Boolean>json("$.alreadyMarked")).isFalse();
		}
		String anCode = owner.get(base + "/students/" + an + "/check-in-code").json("$.code");
		assertThat(teacher.post(checkIn, "{\"code\":\"" + anCode + "\"}").<Boolean>json("$.alreadyMarked")).isTrue();
		assertThat(teacher.post(base + "/classes/" + classId + "/sessions/" + session1 + "/complete", "{}").status()).isEqualTo(200);

		// Buổi 2: điểm danh thủ công — An có mặt, Bình nghỉ có phép (không tính phí).
		String session2 = owner.post(base + "/classes/" + classId + "/sessions", sessionBody(PERIOD.atDay(12))).json("$.id");
		String url2 = base + "/classes/" + classId + "/sessions/" + session2;
		assertThat(teacher.put(url2 + "/attendance", "{\"marks\":[" + mark(anEnrollment, "PRESENT") + "," + mark(binhEnrollment, "ABSENT_EXCUSED") + "]}")
				.status()).isEqualTo(200);
		assertThat(teacher.post(url2 + "/complete", "{}").status()).isEqualTo(200);

		// ---------- Quy trình C: hóa đơn → phát hành → thu tiền từng phần bằng VietQR ----------
		Response anDraft = owner.post(base + "/invoices/drafts", "{\"studentId\":\"" + an + "\",\"period\":\"" + PERIOD + "\"}");
		assertThat(anDraft.status()).isEqualTo(201);
		assertThat(anDraft.<String>json("$.total")).isEqualTo("300000");
		Response binhDraft = owner.post(base + "/invoices/drafts", "{\"studentId\":\"" + binh + "\",\"period\":\"" + PERIOD + "\"}");
		assertThat(binhDraft.<String>json("$.total")).isEqualTo("150000");

		String anInvoice = issue(owner, base, anDraft);
		issue(owner, base, binhDraft);
		assertThat(owner.post(base + "/invoices/drafts", "{\"studentId\":\"" + an + "\",\"period\":\"" + PERIOD + "\"}").status()).isEqualTo(409);

		String qr = base + "/invoices/" + anInvoice + "/payment-qr";
		Response fullQr = owner.get(qr);
		assertThat(fullQr.status()).isEqualTo(200);
		assertThat(fullQr.<String>json("$.amount")).isEqualTo("300000");
		assertThat(fullQr.<String>json("$.payload")).startsWith("000201").contains("5406300000");

		Response partial = payment(owner, base, an, "100000", "CASH", "journey-key-1");
		assertThat(partial.status()).isEqualTo(201);
		// Gửi lại cùng khóa idempotency không tạo phiếu thứ hai.
		payment(owner, base, an, "100000", "CASH", "journey-key-1");
		assertThat(owner.get(base + "/payments?studentId=" + an).<Integer>json("$.totalItems")).isEqualTo(1);
		assertThat(owner.get(qr).<String>json("$.amount")).isEqualTo("200000");
		assertThat(payment(owner, base, an, "999999999", "CASH", "journey-key-too-much").status()).isEqualTo(409);

		assertThat(payment(owner, base, an, "200000", "BANK_TRANSFER", "journey-key-2").status()).isEqualTo(201);
		assertThat(owner.get(qr).status()).isEqualTo(409);

		Response receivables = owner.get(base + "/reports/receivables");
		assertThat(receivables.<List<String>>json("$.items[*].studentName")).containsExactly("Bình");
		assertThat(receivables.<String>json("$.totals.outstandingTotal")).isEqualTo("150000");

		// ---------- Phụ huynh: tài khoản do trung tâm cấp, chỉ thấy con của mình ----------
		String guardian = owner.post(base + "/guardians", "{\"fullName\":\"Mẹ của An\"}").json("$.id");
		assertThat(owner.put(base + "/students/" + an + "/guardians/" + guardian, "{\"relationship\":\"MOTHER\",\"isPrimary\":true}").status()).isEqualTo(200);
		assertThat(owner.post(base + "/guardians/" + guardian + "/account", "{\"identifier\":\"me.an@example.com\",\"initialPassword\":\"" + PASSWORD + "\"}")
				.status()).isEqualTo(201);
		TestHttpClient parent = loggedIn("me.an@example.com");
		String learning = base + "/learning";

		assertThat(parent.get(learning + "/children").<List<String>>json("$.items[*].fullName")).containsExactly("An");
		Response invoices = parent.get(learning + "/children/" + an + "/invoices");
		assertThat(invoices.<String>json("$.items[0].paymentStatus")).isEqualTo("PAID");
		assertThat(invoices.<String>json("$.items[0].paidTotal")).isEqualTo("300000");
		assertThat(parent.get(learning + "/children/" + an + "/attendance").status()).isEqualTo(200);
		assertThat(parent.get(learning + "/children/" + binh + "/invoices").status()).isEqualTo(404);
		assertThat(parent.get(base + "/students").status()).isEqualTo(403);
		assertThat(parent.get(base + "/invoices").status()).isEqualTo(403);

		// ---------- Cách ly và phân quyền xuyên suốt hành trình ----------
		assertThat(teacher.get(base + "/invoices").status()).isEqualTo(403);
		assertThat(teacher.get(base + "/payments").status()).isEqualTo(403);
		assertThat(teacher.get(base + "/reports/receivables").status()).isEqualTo(403);

		userService.createUser("chu.khac@example.com", null, "Chủ khác", PASSWORD);
		String otherTenant = admin.post("/api/v1/platform/tenants",
				"{\"slug\":\"lop-khac\",\"name\":\"Lớp khác\",\"ownerIdentifier\":\"chu.khac@example.com\",\"useExistingAccount\":true}").json("$.id");
		assertThat(provisioning.processNext()).isTrue();
		TestHttpClient otherOwner = loggedIn("chu.khac@example.com");
		for (String path : List.of("/students/" + an, "/invoices/" + anInvoice, "/classes/" + classId)) {
			assertThat(otherOwner.get("/api/v1/tenants/" + otherTenant + path).status()).as("tổ chức khác, cùng ID: " + path).isEqualTo(404);
			assertThat(otherOwner.get(base + path).status()).as("vào thẳng tổ chức không thuộc mình: " + path).isIn(403, 404);
		}
		assertThat(otherOwner.get("/api/v1/tenants/" + otherTenant + "/students").<Integer>json("$.totalItems")).isZero();
	}

	// ---------- hỗ trợ ----------

	private static String sessionBody(LocalDate date) {
		return "{\"date\":\"" + date + "\",\"startTime\":\"18:00\",\"endTime\":\"19:00\"}";
	}

	private static String mark(String enrollmentId, String status) {
		return "{\"enrollmentId\":\"" + enrollmentId + "\",\"status\":\"" + status + "\"}";
	}

	private static String enroll(TestHttpClient owner, String base, String classId, String studentId, String policyId) throws Exception {
		LocalDate from = PERIOD.atDay(1);
		Response enrollment = owner.post(base + "/classes/" + classId + "/enrollments", "{\"studentId\":\"" + studentId + "\",\"effectiveFrom\":\"" + from + "\"}");
		assertThat(enrollment.status()).isEqualTo(201);
		String enrollmentId = enrollment.json("$.id");
		assertThat(owner.post(base + "/classes/" + classId + "/enrollments/" + enrollmentId + "/fee-policies",
				"{\"feePolicyId\":\"" + policyId + "\",\"effectiveFrom\":\"" + from + "\"}").status()).isEqualTo(201);
		return enrollmentId;
	}

	private static String issue(TestHttpClient owner, String base, Response draft) throws Exception {
		Response issued = owner.post(base + "/invoices/" + draft.json("$.id") + "/issue", "{\"version\":" + draft.<Integer>json("$.version") + "}");
		assertThat(issued.status()).isEqualTo(200);
		assertThat(issued.<String>json("$.invoiceNumber")).matches("HD-\\d{4}-\\d{6}");
		return issued.json("$.id");
	}

	private static Response payment(TestHttpClient owner, String base, String studentId, String amount, String method, String key) throws Exception {
		return owner.postWithHeader(base + "/payments", "{\"studentId\":\"" + studentId + "\",\"amount\":\"" + amount + "\",\"method\":\"" + method + "\"}",
				"Idempotency-Key", key);
	}

	private TestHttpClient loggedIn(String email) throws Exception {
		TestHttpClient client = new TestHttpClient(port);
		client.get("/api/v1/auth/csrf");
		Response login = client.post("/api/v1/auth/login", "{\"identifier\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}");
		assertThat(login.status()).isEqualTo(200);
		return client;
	}

}
