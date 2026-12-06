package com.classos.learning;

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

/**
 * TASK-024: cấp/thu hồi tài khoản người giám hộ và Learning Portal. Trọng tâm là BR-010/SEC-005: phụ huynh chỉ thấy con có liên kết ACTIVE của
 * chính mình, mất quyền ngay khi thu hồi, và không chạm được cổng quản lý.
 */
class LearningPortalApiIT extends AbstractTenantIT {

	private static final String PASSWORD = "mat-khau-dung-123";
	private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
	private static final LocalDate TODAY = LocalDate.now(ZONE);
	private static final YearMonth PERIOD = YearMonth.now(ZONE).minusMonths(1);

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
	@DisplayName("Cấp tài khoản: tạo mới khi chưa có (cần mật khẩu khởi tạo), gắn tài khoản sẵn có, chặn gắn lặp, chặn người giám hộ đã lưu trữ, phụ huynh tự đăng nhập được")
	void shouldGrantGuardianAccount() throws Exception {
		String guardian = ownerA.post(guardians(), "{\"fullName\":\"Mẹ của An\"}").json("$.id");
		assertThat(ownerA.get(guardians() + "/" + guardian + "/account").<Boolean>json("$.linked")).isFalse();

		// Chưa có tài khoản và không có mật khẩu khởi tạo: không tự tạo.
		assertThat(ownerA.post(account(guardian), "{\"identifier\":\"me.an@example.com\"}").status()).isEqualTo(404);
		assertThat(ownerA.post(account(guardian), "{\"identifier\":\"me.an@example.com\",\"initialPassword\":\"ngan\"}").status()).isEqualTo(400);

		Response granted = ownerA.post(account(guardian), "{\"identifier\":\"me.an@example.com\",\"initialPassword\":\"" + PASSWORD + "\"}");
		assertThat(granted.status()).isEqualTo(201);
		assertThat(granted.<Boolean>json("$.linked")).isTrue();
		assertThat(granted.<Boolean>json("$.createdAccount")).isTrue();
		assertThat(granted.<String>json("$.email")).isEqualTo("me.an@example.com");
		assertThat(granted.body()).doesNotContain(PASSWORD);

		Response status = ownerA.get(account(guardian));
		assertThat(status.<Boolean>json("$.linked")).isTrue();
		assertThat(status.<String>json("$.userId")).isEqualTo(granted.json("$.userId"));
		assertThat(loggedIn("me.an@example.com").get(learning(a) + "/children").status()).isEqualTo(200);

		// Gắn lặp, hoặc gắn cùng tài khoản cho người giám hộ khác: 409.
		assertThat(ownerA.post(account(guardian), "{\"identifier\":\"me.an@example.com\"}").status()).isEqualTo(409);
		String other = ownerA.post(guardians(), "{\"fullName\":\"Người khác\"}").json("$.id");
		assertThat(ownerA.post(account(other), "{\"identifier\":\"me.an@example.com\"}").status()).isEqualTo(409);

		// Tài khoản sẵn có (đã là nhân viên của tổ chức khác) gắn được mà không tạo mới; nhân viên cùng tổ chức thì không (đã là thành viên).
		userService.createUser("co.san@example.com", null, "Có sẵn", PASSWORD);
		Response existing = ownerA.post(account(other), "{\"identifier\":\"co.san@example.com\"}");
		assertThat(existing.status()).isEqualTo(201);
		assertThat(existing.<Boolean>json("$.createdAccount")).isFalse();
		String third = ownerA.post(guardians(), "{\"fullName\":\"Thứ ba\"}").json("$.id");
		assertThat(ownerA.post(account(third), "{\"identifier\":\"chu.a@example.com\"}").status()).isEqualTo(409);

		String archived = ownerA.post(guardians(), "{\"fullName\":\"Đã lưu trữ\"}").json("$.id");
		ownerA.post(guardians() + "/" + archived + "/archive", "{}");
		assertThat(ownerA.post(account(archived), "{\"identifier\":\"luu.tru@example.com\",\"initialPassword\":\"" + PASSWORD + "\"}").status()).isEqualTo(409);
		assertThat(ownerA.get(account(UUID.randomUUID().toString())).status()).isEqualTo(404);
	}

	@Test
	@DisplayName("Chỉ người có guardian.manage mới cấp/thu hồi tài khoản (giáo viên, kế toán, phụ huynh bị 403); tenant khác không thấy người giám hộ")
	void shouldProtectAccountManagement() throws Exception {
		String guardian = ownerA.post(guardians(), "{\"fullName\":\"Mẹ\"}").json("$.id");
		grant(a, "gv@example.com", TenantRole.TEACHER);
		grant(a, "kt@example.com", TenantRole.ACCOUNTANT);
		String body = "{\"identifier\":\"phu.huynh@example.com\",\"initialPassword\":\"" + PASSWORD + "\"}";
		for (String email : List.of("gv@example.com", "kt@example.com")) {
			TestHttpClient client = loggedIn(email);
			assertThat(client.post(account(guardian), body).status()).isEqualTo(403);
			assertThat(client.get(account(guardian)).status()).isEqualTo(403);
			assertThat(client.post(account(guardian) + "/revoke", "{}").status()).isEqualTo(403);
		}
		assertThat(ownerA.post(account(guardian), body).status()).isEqualTo(201);
		TestHttpClient parent = loggedIn("phu.huynh@example.com");
		assertThat(parent.post(account(guardian) + "/revoke", "{}").status()).isEqualTo(403);
		assertThat(parent.get(guardians()).status()).isEqualTo(403);

		TestHttpClient ownerB = loggedIn("chu.b@example.com");
		assertThat(ownerB.get("/api/v1/tenants/" + b.id() + "/guardians/" + guardian + "/account").status()).isEqualTo(404);
	}

	@Test
	@DisplayName("SEC-005: phụ huynh chỉ xem con của mình; con người khác, ID bịa hoặc ID hóa đơn của con khác đều 404; người giám hộ khác thấy phần của họ")
	void shouldShowOnlyOwnChildren() throws Exception {
		Fixture f = fixture();
		TestHttpClient meAn = loggedIn("me.an@example.com");
		TestHttpClient boBinh = loggedIn("bo.binh@example.com");

		Response children = meAn.get(learning(a) + "/children");
		assertThat(children.status()).isEqualTo(200);
		assertThat(children.<List<String>>json("$.items[*].fullName")).containsExactly("An");
		assertThat(children.<String>json("$.items[0].relationship")).isEqualTo("MOTHER");
		assertThat(children.<Boolean>json("$.items[0].isPrimary")).isTrue();
		assertThat(children.<List<String>>json("$.items[0].classes[*].className")).containsExactly("Toán");
		assertThat(boBinh.get(learning(a) + "/children").<List<String>>json("$.items[*].fullName")).containsExactly("Bình");

		for (String path : List.of("/schedule", "/attendance", "/invoices", "/payments")) {
			assertThat(meAn.get(child(f.an) + path).status()).as("con của mình " + path).isEqualTo(200);
			assertThat(meAn.get(child(f.binh) + path).status()).as("con người khác " + path).isEqualTo(404);
			assertThat(meAn.get(child(UUID.randomUUID().toString()) + path).status()).as("ID bịa " + path).isEqualTo(404);
		}
		assertThat(meAn.get(child(f.binh) + "/invoices/" + f.binhInvoice).status()).isEqualTo(404);
		// Cùng học viên của mình nhưng hóa đơn thuộc học viên khác: cũng 404.
		assertThat(meAn.get(child(f.an) + "/invoices/" + f.binhInvoice).status()).isEqualTo(404);
		assertThat(meAn.get(child(f.an) + "/invoices/" + UUID.randomUUID()).status()).isEqualTo(404);
	}

	@Test
	@DisplayName("Lịch học: theo ghi danh và khoảng ngày (mặc định 30 ngày từ hôm nay), gồm buổi đã hủy kèm lý do; khoảng ngày sai bị từ chối")
	void shouldShowSchedule() throws Exception {
		Fixture f = fixture();
		TestHttpClient meAn = loggedIn("me.an@example.com");

		Response upcoming = meAn.get(child(f.an) + "/schedule");
		assertThat(upcoming.status()).isEqualTo(200);
		assertThat(upcoming.<String>json("$.from")).isEqualTo(TODAY.toString());
		assertThat(upcoming.<String>json("$.to")).isEqualTo(TODAY.plusDays(30).toString());
		assertThat(upcoming.<List<String>>json("$.items[*].status")).containsExactly("SCHEDULED", "CANCELLED");
		assertThat(upcoming.<List<String>>json("$.items[*].className")).containsExactly("Toán", "Toán");
		assertThat(upcoming.<List<String>>json("$.items[?(@.status=='CANCELLED')].cancelReason")).containsExactly("Giáo viên bận");

		Response past = meAn.get(child(f.an) + "/schedule?from=" + PERIOD.atDay(1) + "&to=" + PERIOD.atEndOfMonth());
		assertThat(past.<List<String>>json("$.items[*].status")).containsExactly("COMPLETED", "COMPLETED");
		// Bình ghi danh sau An nên buổi trước ngày ghi danh không hiện: lịch của Bình chỉ có buổi từ ngày 12.
		TestHttpClient boBinh = loggedIn("bo.binh@example.com");
		assertThat(boBinh.get(child(f.binh) + "/schedule?from=" + PERIOD.atDay(1) + "&to=" + PERIOD.atEndOfMonth()).<List<String>>json("$.items[*].status"))
				.containsExactly("COMPLETED");

		assertThat(meAn.get(child(f.an) + "/schedule?from=" + TODAY + "&to=" + TODAY.minusDays(1)).status()).isEqualTo(400);
		assertThat(meAn.get(child(f.an) + "/schedule?from=" + TODAY + "&to=" + TODAY.plusDays(94)).status()).isEqualTo(400);
		assertThat(meAn.get(child(f.an) + "/schedule?from=khong-phai-ngay").status()).isEqualTo(400);
	}

	@Test
	@DisplayName("Chuyên cần: chỉ buổi đã chốt, có đếm theo trạng thái, không lộ ghi chú của giáo viên")
	void shouldShowAttendance() throws Exception {
		Fixture f = fixture();
		TestHttpClient meAn = loggedIn("me.an@example.com");

		Response all = meAn.get(child(f.an) + "/attendance?from=" + PERIOD.atDay(1) + "&to=" + TODAY);
		assertThat(all.status()).isEqualTo(200);
		assertThat(all.<List<String>>json("$.items[*].status")).containsExactly("LATE", "PRESENT");
		assertThat(all.<Integer>json("$.totals.present")).isEqualTo(1);
		assertThat(all.<Integer>json("$.totals.late")).isEqualTo(1);
		assertThat(all.<Integer>json("$.totals.absentExcused")).isZero();
		assertThat(all.body()).doesNotContain("ghi chú riêng").doesNotContain("\"note\"");

		assertThat(meAn.get(child(f.an) + "/attendance?from=" + TODAY.minusDays(400) + "&to=" + TODAY).status()).isEqualTo(400);
		assertThat(meAn.get(child(f.an) + "/attendance").status()).isEqualTo(200);
	}

	@Test
	@DisplayName("Hóa đơn và thanh toán: chỉ hóa đơn đã phát hành (không nháp, không đã hủy), có công nợ và dòng chi tiết; phiếu thu đã hủy không hiện")
	void shouldShowInvoicesAndPayments() throws Exception {
		Fixture f = fixture();
		TestHttpClient meAn = loggedIn("me.an@example.com");

		Response invoices = meAn.get(child(f.an) + "/invoices");
		assertThat(invoices.status()).isEqualTo(200);
		assertThat(invoices.<List<String>>json("$.items[*].id")).containsExactly(f.anInvoice);
		assertThat(invoices.<String>json("$.items[0].invoiceNumber")).startsWith("HD-");
		assertThat(invoices.<String>json("$.items[0].total")).isEqualTo("300000");
		assertThat(invoices.<String>json("$.items[0].paidTotal")).isEqualTo("100000");
		assertThat(invoices.<String>json("$.items[0].outstandingTotal")).isEqualTo("200000");
		assertThat(invoices.<String>json("$.items[0].paymentStatus")).isEqualTo("PARTIAL");

		Response detail = meAn.get(child(f.an) + "/invoices/" + f.anInvoice);
		assertThat(detail.status()).isEqualTo(200);
		assertThat(detail.<String>json("$.invoice.payableTotal")).isEqualTo("300000");
		assertThat(detail.<Integer>json("$.items[0].quantity")).isEqualTo(2);
		assertThat(detail.<String>json("$.items[0].unitAmount")).isEqualTo("150000");
		assertThat(detail.<String>json("$.items[0].amount")).isEqualTo("300000");
		assertThat(detail.<String>json("$.items[0].className")).isEqualTo("Toán");
		assertThat(detail.<List<Object>>json("$.adjustments")).isEmpty();

		// Giảm giá có lý do hiện cho phụ huynh và đổi số phải thu.
		assertThat(ownerA.post(base(a) + "/invoices/" + f.anInvoice + "/adjustments", "{\"amount\":\"-50000\",\"reason\":\"Giảm giá anh em\"}").status())
				.isEqualTo(201);
		Response adjusted = meAn.get(child(f.an) + "/invoices/" + f.anInvoice);
		assertThat(adjusted.<String>json("$.invoice.payableTotal")).isEqualTo("250000");
		assertThat(adjusted.<String>json("$.invoice.outstandingTotal")).isEqualTo("150000");
		assertThat(adjusted.<List<String>>json("$.adjustments[*].reason")).containsExactly("Giảm giá anh em");

		Response payments = meAn.get(child(f.an) + "/payments");
		assertThat(payments.status()).isEqualTo(200);
		assertThat(payments.<List<String>>json("$.items[*].amount")).containsExactly("100000");
		assertThat(payments.<String>json("$.items[0].method")).isEqualTo("CASH");
		assertThat(payments.<List<String>>json("$.items[0].allocations[*].invoiceId")).containsExactly(f.anInvoice);
		assertThat(payments.<List<String>>json("$.items[0].allocations[*].amount")).containsExactly("100000");
		assertThat(payments.body()).doesNotContain("idempotency").doesNotContain("recordedBy").doesNotContain("note");

		// Phiếu thu bị hủy và hóa đơn bị hủy biến mất khỏi cổng phụ huynh.
		String voidedPayment = ownerA.get(base(a) + "/payments?studentId=" + f.an).<String>json("$.items[0].id");
		assertThat(ownerA.post(base(a) + "/payments/" + voidedPayment + "/void", "{\"reason\":\"Nhập nhầm\"}").status()).isEqualTo(200);
		assertThat(meAn.get(child(f.an) + "/payments").<List<Object>>json("$.items")).isEmpty();
		assertThat(meAn.get(child(f.an) + "/invoices").<String>json("$.items[0].paymentStatus")).isEqualTo("UNPAID");
		assertThat(ownerA.post(base(a) + "/invoices/" + f.anInvoice + "/void", "{\"reason\":\"Lập sai\"}").status()).isEqualTo(200);
		assertThat(meAn.get(child(f.an) + "/invoices").<List<Object>>json("$.items")).isEmpty();
		assertThat(meAn.get(child(f.an) + "/invoices/" + f.anInvoice).status()).isEqualTo(404);
	}

	@Test
	@DisplayName("Thu hồi có hiệu lực ngay: gỡ liên kết con, lưu trữ người giám hộ hoặc thu hồi tài khoản đều chặn truy cập ở request kế tiếp; liên kết lại thì xem lại được")
	void shouldLoseAccessImmediatelyWhenRevoked() throws Exception {
		Fixture f = fixture();
		TestHttpClient meAn = loggedIn("me.an@example.com");
		assertThat(meAn.get(child(f.an) + "/invoices").status()).isEqualTo(200);

		// 1) Gỡ liên kết giám hộ với học viên.
		assertThat(ownerA.post(students() + "/" + f.an + "/guardians/" + f.anGuardian + "/revoke", "{}").status()).isEqualTo(200);
		assertThat(meAn.get(child(f.an) + "/invoices").status()).isEqualTo(404);
		assertThat(meAn.get(learning(a) + "/children").<List<Object>>json("$.items")).isEmpty();
		assertThat(ownerA.put(students() + "/" + f.an + "/guardians/" + f.anGuardian, "{\"relationship\":\"MOTHER\",\"isPrimary\":true}").status()).isEqualTo(200);
		assertThat(meAn.get(child(f.an) + "/invoices").status()).isEqualTo(200);

		// 2) Lưu trữ người giám hộ.
		assertThat(ownerA.post(guardians() + "/" + f.anGuardian + "/archive", "{}").status()).isEqualTo(200);
		assertThat(meAn.get(child(f.an) + "/invoices").status()).isEqualTo(404);
		assertThat(ownerA.post(guardians() + "/" + f.anGuardian + "/restore", "{}").status()).isEqualTo(200);
		assertThat(meAn.get(child(f.an) + "/invoices").status()).isEqualTo(200);

		// 3) Thu hồi tài khoản: mất cả quyền vào tổ chức; người giám hộ còn hồ sơ nhưng chưa có tài khoản và cấp lại được.
		Response revoked = ownerA.post(account(f.anGuardian) + "/revoke", "{}");
		assertThat(revoked.status()).isEqualTo(200);
		assertThat(revoked.<Boolean>json("$.linked")).isFalse();
		assertThat(meAn.get(child(f.an) + "/invoices").status()).isIn(403, 404);
		assertThat(meAn.get(learning(a) + "/children").status()).isIn(403, 404);
		assertThat(ownerA.post(account(f.anGuardian) + "/revoke", "{}").status()).isEqualTo(409);
		assertThat(ownerA.post(account(f.anGuardian), "{\"identifier\":\"me.an@example.com\"}").status()).isEqualTo(201);
		assertThat(loggedIn("me.an@example.com").get(child(f.an) + "/invoices").status()).isEqualTo(200);
	}

	@Test
	@DisplayName("Ranh giới cổng: chưa đăng nhập 401; chủ tổ chức/giáo viên/kế toán không vào Learning Portal; phụ huynh không vào cổng quản lý; tenant khác bị chặn")
	void shouldKeepPortalsApart() throws Exception {
		Fixture f = fixture();
		grant(a, "gv@example.com", TenantRole.TEACHER);
		grant(a, "kt@example.com", TenantRole.ACCOUNTANT);
		assertThat(new TestHttpClient(port).get(learning(a) + "/children").status()).isEqualTo(401);

		for (String email : List.of("chu.a@example.com", "gv@example.com", "kt@example.com")) {
			TestHttpClient staff = loggedIn(email);
			assertThat(staff.get(learning(a) + "/children").status()).as(email).isEqualTo(403);
			assertThat(staff.get(child(f.an) + "/invoices").status()).as(email).isEqualTo(403);
		}

		TestHttpClient meAn = loggedIn("me.an@example.com");
		for (String path : List.of("/students", "/guardians", "/classes", "/invoices", "/payments", "/reports/receivables", "/fee-policies", "/sessions")) {
			assertThat(meAn.get(base(a) + path).status()).as("cổng quản lý " + path).isEqualTo(403);
		}
		assertThat(meAn.postWithHeader(base(a) + "/payments", "{\"studentId\":\"" + f.an + "\",\"amount\":\"1000\",\"method\":\"CASH\"}", "Idempotency-Key", "parent-key-001").status()).isEqualTo(403);

		// Phụ huynh của tổ chức A không đọc được tổ chức B (không phải thành viên) dù biết ID.
		assertThat(meAn.get(learning(b) + "/children").status()).isIn(403, 404);
		assertThat(meAn.get("/api/v1/tenants/" + b.id() + "/learning/children/" + f.an + "/invoices").status()).isIn(403, 404);
	}

	@Test
	@DisplayName("Cô lập tenant: cùng tài khoản là phụ huynh ở hai tổ chức chỉ thấy con của từng tổ chức; học viên tổ chức này không đọc được từ tổ chức kia")
	void shouldIsolateTenantsForSameAccount() throws Exception {
		Fixture f = fixture();
		TestHttpClient ownerB = loggedIn("chu.b@example.com");
		String studentB = ownerB.post("/api/v1/tenants/" + b.id() + "/students", "{\"fullName\":\"Cường\"}").json("$.id");
		String guardianB = ownerB.post("/api/v1/tenants/" + b.id() + "/guardians", "{\"fullName\":\"Mẹ Cường\"}").json("$.id");
		assertThat(ownerB.put("/api/v1/tenants/" + b.id() + "/students/" + studentB + "/guardians/" + guardianB, "{\"relationship\":\"MOTHER\",\"isPrimary\":true}").status())
				.isEqualTo(200);
		// Cùng tài khoản me.an@example.com làm phụ huynh ở tổ chức B.
		assertThat(ownerB.post("/api/v1/tenants/" + b.id() + "/guardians/" + guardianB + "/account", "{\"identifier\":\"me.an@example.com\"}").status()).isEqualTo(201);

		TestHttpClient parent = loggedIn("me.an@example.com");
		assertThat(parent.get(learning(a) + "/children").<List<String>>json("$.items[*].fullName")).containsExactly("An");
		assertThat(parent.get(learning(b) + "/children").<List<String>>json("$.items[*].fullName")).containsExactly("Cường");
		assertThat(parent.get(child(f.an) + "/invoices").status()).isEqualTo(200);
		assertThat(parent.get(learning(b) + "/children/" + f.an + "/invoices").status()).isEqualTo(404);
		assertThat(parent.get(learning(a) + "/children/" + studentB + "/invoices").status()).isEqualTo(404);
	}

	// ---------- Hỗ trợ ----------

	/**
	 * Lớp Toán. An (mẹ: me.an) ghi danh từ đầu kỳ trước: hai buổi đã chốt (PRESENT ngày 5, LATE ngày 12), hóa đơn kỳ trước 300.000đ đã phát hành,
	 * thu 100.000đ. Bình (bố: bo.binh) ghi danh từ ngày 12 kỳ trước: một buổi đã chốt, hóa đơn kỳ trước đã phát hành. Còn một hóa đơn nháp của An
	 * không tồn tại (kỳ này chưa kết thúc) nên không có gì để lộ; thêm hai buổi tương lai (một đã hủy).
	 */
	private final class Fixture {

		final String classId;
		final String an;
		final String binh;
		final String anGuardian;
		final String anInvoice;
		final String binhInvoice;

		Fixture() throws Exception {
			classId = ownerA.post(classes(), "{\"name\":\"Toán\"}").json("$.id");
			assertThat(ownerA.post(classes() + "/" + classId + "/status", "{\"target\":\"ACTIVE\"}").status()).isEqualTo(200);
			String policy = ownerA.post(base(a) + "/fee-policies", "{\"name\":\"Theo buổi 150k\",\"type\":\"PER_SESSION\",\"amount\":\"150000\"}").json("$.id");
			an = ownerA.post(students(), "{\"fullName\":\"An\"}").json("$.id");
			binh = ownerA.post(students(), "{\"fullName\":\"Bình\"}").json("$.id");
			String anEnrollment = enroll(an, PERIOD.atDay(1), policy);
			String binhEnrollment = enroll(binh, PERIOD.atDay(12), policy);
			closedSession(PERIOD.atDay(5), mark(anEnrollment, "PRESENT"));
			closedSession(PERIOD.atDay(12), mark(anEnrollment, "LATE"), mark(binhEnrollment, "PRESENT"));

			anGuardian = guardianWithAccount("Mẹ của An", "me.an@example.com", an, "MOTHER");
			guardianWithAccount("Bố của Bình", "bo.binh@example.com", binh, "FATHER");

			anInvoice = issue(an);
			binhInvoice = issue(binh);
			String payment = "{\"studentId\":\"" + an + "\",\"amount\":\"100000\",\"method\":\"CASH\"}";
			assertThat(ownerA.postWithHeader(base(a) + "/payments", payment, "Idempotency-Key", "learning-key-1").status()).isEqualTo(201);

			ownerA.post(classes() + "/" + classId + "/sessions", "{\"date\":\"" + TODAY.plusDays(2) + "\",\"startTime\":\"18:00\",\"endTime\":\"19:00\"}");
			String cancelled = ownerA.post(classes() + "/" + classId + "/sessions", "{\"date\":\"" + TODAY.plusDays(3) + "\",\"startTime\":\"18:00\",\"endTime\":\"19:00\"}")
					.json("$.id");
			assertThat(ownerA.post(classes() + "/" + classId + "/sessions/" + cancelled + "/cancel", "{\"reason\":\"Giáo viên bận\"}").status()).isEqualTo(200);
		}

		private String enroll(String studentId, LocalDate from, String policyId) throws Exception {
			Response response = ownerA.post(classes() + "/" + classId + "/enrollments", "{\"studentId\":\"" + studentId + "\",\"effectiveFrom\":\"" + from + "\"}");
			assertThat(response.status()).isEqualTo(201);
			String enrollmentId = response.json("$.id");
			assertThat(ownerA.post(classes() + "/" + classId + "/enrollments/" + enrollmentId + "/fee-policies",
					"{\"feePolicyId\":\"" + policyId + "\",\"effectiveFrom\":\"" + from + "\"}").status()).isEqualTo(201);
			return enrollmentId;
		}

		private void closedSession(LocalDate date, String... marks) throws Exception {
			String sessionId = ownerA.post(classes() + "/" + classId + "/sessions", "{\"date\":\"" + date + "\",\"startTime\":\"18:00\",\"endTime\":\"19:00\"}").json("$.id");
			String url = classes() + "/" + classId + "/sessions/" + sessionId;
			assertThat(ownerA.put(url + "/attendance", "{\"marks\":[" + String.join(",", marks) + "]}").status()).isEqualTo(200);
			assertThat(ownerA.post(url + "/complete", "{}").status()).isEqualTo(200);
		}

		private String guardianWithAccount(String name, String email, String studentId, String relationship) throws Exception {
			String guardianId = ownerA.post(guardians(), "{\"fullName\":\"" + name + "\"}").json("$.id");
			assertThat(ownerA.put(students() + "/" + studentId + "/guardians/" + guardianId, "{\"relationship\":\"" + relationship + "\",\"isPrimary\":true}").status())
					.isEqualTo(200);
			assertThat(ownerA.post(account(guardianId), "{\"identifier\":\"" + email + "\",\"initialPassword\":\"" + PASSWORD + "\"}").status()).isEqualTo(201);
			return guardianId;
		}

		private String issue(String studentId) throws Exception {
			Response draft = ownerA.post(base(a) + "/invoices/drafts", "{\"studentId\":\"" + studentId + "\",\"period\":\"" + PERIOD + "\"}");
			assertThat(draft.status()).isEqualTo(201);
			Response issued = ownerA.post(base(a) + "/invoices/" + draft.json("$.id") + "/issue", "{\"version\":" + draft.<Integer>json("$.version") + "}");
			assertThat(issued.status()).isEqualTo(200);
			return issued.json("$.id");
		}

	}

	private Fixture fixture() throws Exception {
		return new Fixture();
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
		Response login = client.post("/api/v1/auth/login", "{\"identifier\":\"" + email + "\",\"password\":\"" + PASSWORD + "\"}");
		assertThat(login.status()).isEqualTo(200);
		return client;
	}

	private static String base(ProvisionedTenant tenant) {
		return "/api/v1/tenants/" + tenant.id();
	}

	private static String learning(ProvisionedTenant tenant) {
		return base(tenant) + "/learning";
	}

	private String child(String studentId) {
		return learning(a) + "/children/" + studentId;
	}

	private String students() {
		return base(a) + "/students";
	}

	private String guardians() {
		return base(a) + "/guardians";
	}

	private String account(String guardianId) {
		return guardians() + "/" + guardianId + "/account";
	}

	private String classes() {
		return base(a) + "/classes";
	}

}
