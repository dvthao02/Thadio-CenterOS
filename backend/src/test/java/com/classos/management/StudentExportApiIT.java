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

/** Xuất dữ liệu cá nhân của một học viên: đầy đủ, đúng học viên, chỉ OWNER, cách ly tenant, có audit và không lộ bí mật điểm danh. */
class StudentExportApiIT extends AbstractTenantIT {

	private static final String PASSWORD = "mat-khau-dung-123";
	private static final YearMonth PERIOD = YearMonth.now(ZoneId.of("Asia/Ho_Chi_Minh")).minusMonths(1);

	@Value("${local.server.port}")
	private int port;

	@Autowired
	private UserService userService;

	@Autowired
	private MembershipService membershipService;

	private ProvisionedTenant a;
	private ProvisionedTenant b;
	private TestHttpClient ownerA;
	private String an;
	private String binh;
	private String anInvoice;

	@BeforeEach
	void setUp() throws Exception {
		TestPostgres.clearIdentity();
		TestPostgres.clearTenants();
		a = provisionTenant("to-chuc-a", "chu.a@example.com");
		b = provisionTenant("to-chuc-b", "chu.b@example.com");
		ownerA = loggedIn("chu.a@example.com");

		String classId = ownerA.post(base(a) + "/classes", "{\"name\":\"Toán\"}").json("$.id");
		ownerA.post(base(a) + "/classes/" + classId + "/status", "{\"target\":\"ACTIVE\"}");
		String policy = ownerA.post(base(a) + "/fee-policies", "{\"name\":\"150k\",\"type\":\"PER_SESSION\",\"amount\":\"150000\"}").json("$.id");
		an = ownerA.post(base(a) + "/students", "{\"fullName\":\"An\",\"phone\":\"0901234567\",\"note\":\"Hay quên vở\"}").json("$.id");
		binh = ownerA.post(base(a) + "/students", "{\"fullName\":\"Bình\"}").json("$.id");
		String anEnrollment = enroll(classId, an, policy);
		String binhEnrollment = enroll(classId, binh, policy);
		String session = ownerA.post(base(a) + "/classes/" + classId + "/sessions", "{\"date\":\"" + PERIOD.atDay(5) + "\",\"startTime\":\"18:00\",\"endTime\":\"19:00\"}").json("$.id");
		String url = base(a) + "/classes/" + classId + "/sessions/" + session;
		ownerA.put(url + "/attendance", "{\"marks\":[" + mark(anEnrollment, "PRESENT") + "," + mark(binhEnrollment, "PRESENT") + "]}");
		ownerA.post(url + "/complete", "{}");
		String guardian = ownerA.post(base(a) + "/guardians", "{\"fullName\":\"Mẹ của An\",\"phone\":\"0912345678\"}").json("$.id");
		ownerA.put(base(a) + "/students/" + an + "/guardians/" + guardian, "{\"relationship\":\"MOTHER\",\"isPrimary\":true}");
		anInvoice = issue(an);
		issue(binh);
		ownerA.postWithHeader(base(a) + "/payments", "{\"studentId\":\"" + an + "\",\"amount\":\"100000\",\"method\":\"CASH\"}", "Idempotency-Key", "export-key-1");
		ownerA.postWithHeader(base(a) + "/payments", "{\"studentId\":\"" + binh + "\",\"amount\":\"50000\",\"method\":\"CASH\"}", "Idempotency-Key", "export-key-2");
	}

	@Test
	@DisplayName("OWNER xuất đủ hồ sơ, người giám hộ, ghi danh, điểm danh, hóa đơn kèm dòng, phiếu thu kèm phân bổ của đúng học viên; tiền là chuỗi đồng; không lộ mã điểm danh; có audit")
	void shouldExportEverythingAboutOneStudent() throws Exception {
		Response response = ownerA.get(base(a) + "/students/" + an + "/data-export");

		assertThat(response.status()).isEqualTo(200);
		assertThat(response.headers().firstValue("Content-Disposition").orElse("")).startsWith("attachment").contains(an);
		assertThat(response.headers().firstValue("Cache-Control").orElse("")).contains("no-store");
		assertThat(response.<String>json("$.student.fullName")).isEqualTo("An");
		assertThat(response.<String>json("$.student.phone")).isEqualTo("0901234567");
		assertThat(response.<String>json("$.student.note")).isEqualTo("Hay quên vở");
		assertThat(response.<List<String>>json("$.guardians[*].fullName")).containsExactly("Mẹ của An");
		assertThat(response.<String>json("$.guardians[0].relationship")).isEqualTo("MOTHER");
		assertThat(response.<List<String>>json("$.enrollments[*].className")).containsExactly("Toán");
		assertThat(response.<List<String>>json("$.attendance[*].status")).containsExactly("PRESENT");
		assertThat(response.<List<String>>json("$.invoices[*].id")).containsExactly(anInvoice);
		assertThat(response.<String>json("$.invoices[0].total")).isEqualTo("150000");
		assertThat(response.<List<String>>json("$.invoices[0].items[*].amount")).containsExactly("150000");
		assertThat(response.<List<String>>json("$.payments[*].amount")).containsExactly("100000");
		assertThat(response.<List<String>>json("$.payments[0].allocations[*].amount")).containsExactly("100000");
		assertThat(response.<String>json("$.exportedAt")).isNotBlank();

		// Không lẫn dữ liệu của học viên khác, và không lộ mã điểm danh (bí mật dùng quét thẻ).
		assertThat(response.body()).doesNotContain("Bình").doesNotContain("checkInCode").doesNotContain("check_in_code");
		String code = ownerA.get(base(a) + "/students/" + an + "/check-in-code").json("$.code");
		assertThat(response.body()).doesNotContain(code);

		assertThat(TestPostgres.scalar("SELECT count(*) FROM \"" + a.schema() + "\".audit_events WHERE action = 'student.data_exported' AND entity_id = ?::uuid", an))
				.isEqualTo(1L);
	}

	@Test
	@DisplayName("Chỉ OWNER có data.export: quản lý, kế toán, giáo viên, phụ huynh bị 403; chưa đăng nhập 401; ID bịa 404; tổ chức khác không xuất được học viên của mình (404)")
	void shouldRestrictExportToOwner() throws Exception {
		grant(a, "ql@example.com", TenantRole.MANAGER);
		grant(a, "kt@example.com", TenantRole.ACCOUNTANT);
		grant(a, "gv@example.com", TenantRole.TEACHER);
		for (String email : List.of("ql@example.com", "kt@example.com", "gv@example.com")) {
			assertThat(loggedIn(email).get(base(a) + "/students/" + an + "/data-export").status()).as(email).isEqualTo(403);
		}
		assertThat(new TestHttpClient(port).get(base(a) + "/students/" + an + "/data-export").status()).isEqualTo(401);
		assertThat(ownerA.get(base(a) + "/students/" + UUID.randomUUID() + "/data-export").status()).isEqualTo(404);

		TestHttpClient ownerB = loggedIn("chu.b@example.com");
		assertThat(ownerB.get(base(b) + "/students/" + an + "/data-export").status()).isEqualTo(404);
		assertThat(ownerB.get(base(a) + "/students/" + an + "/data-export").status()).isIn(403, 404);
	}

	// ---------- hỗ trợ ----------

	private String enroll(String classId, String studentId, String policyId) throws Exception {
		LocalDate from = PERIOD.atDay(1);
		String enrollmentId = ownerA.post(base(a) + "/classes/" + classId + "/enrollments", "{\"studentId\":\"" + studentId + "\",\"effectiveFrom\":\"" + from + "\"}").json("$.id");
		ownerA.post(base(a) + "/classes/" + classId + "/enrollments/" + enrollmentId + "/fee-policies", "{\"feePolicyId\":\"" + policyId + "\",\"effectiveFrom\":\"" + from + "\"}");
		return enrollmentId;
	}

	private String issue(String studentId) throws Exception {
		Response draft = ownerA.post(base(a) + "/invoices/drafts", "{\"studentId\":\"" + studentId + "\",\"period\":\"" + PERIOD + "\"}");
		Response issued = ownerA.post(base(a) + "/invoices/" + draft.json("$.id") + "/issue", "{\"version\":" + draft.<Integer>json("$.version") + "}");
		assertThat(issued.status()).isEqualTo(200);
		return issued.json("$.id");
	}

	private static String mark(String enrollmentId, String status) {
		return "{\"enrollmentId\":\"" + enrollmentId + "\",\"status\":\"" + status + "\"}";
	}

	private void grant(ProvisionedTenant tenant, String email, TenantRole role) {
		UUID userId = userService.createUser(email, null, email, PASSWORD).getId();
		membershipService.grant(tenant.id(), userId, Set.of(role));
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
