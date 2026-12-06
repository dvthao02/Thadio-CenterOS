package com.classos.management;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.YearMonth;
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

/** TASK-020 (FIN-001, FIN-002): hóa đơn nháp theo kỳ tháng, tính từ buổi đã chốt và chính sách hiệu lực; tạo lại là idempotent. */
class InvoiceApiIT extends AbstractTenantIT {

	private static final String PASSWORD = "mat-khau-dung-123";
	private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
	private static final LocalDate TODAY = LocalDate.now(ZONE);
	/** Kỳ tháng trước: mọi ngày học đều ở quá khứ nên điểm danh/chốt được, và không đổi theo ngày chạy test. */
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
	@DisplayName("FIN-001: tính đúng theo buổi đã chốt — có mặt/đi muộn/vắng không phép tính, vắng có phép không tính; tiền là chuỗi số nguyên đồng")
	void shouldCalculateDraftFromClosedSessions() throws Exception {
		Fixture f = fixture();
		Response created = ownerA.post(drafts(), draft(f.an));
		assertThat(created.status()).isEqualTo(201);
		assertThat(created.<String>json("$.status")).isEqualTo("DRAFT");
		assertThat(created.<String>json("$.period")).isEqualTo(PERIOD.toString());
		assertThat(created.<String>json("$.studentName")).isEqualTo("An");
		assertThat(created.<String>json("$.currency")).isEqualTo("VND");
		assertThat(created.<Object>json("$.total")).isEqualTo("300000");
		assertThat((Object) created.json("$.invoiceNumber")).isNull();
		assertThat(created.<List<Object>>json("$.items")).hasSize(1);
		assertThat(created.<String>json("$.items[0].type")).isEqualTo("SESSION_FEE");
		assertThat(created.<Integer>json("$.items[0].quantity")).isEqualTo(2);
		assertThat(created.<Object>json("$.items[0].unitAmount")).isEqualTo("150000");
		assertThat(created.<Object>json("$.items[0].amount")).isEqualTo("300000");
		assertThat(created.<String>json("$.items[0].className")).isEqualTo("Toán");
		assertThat(created.<String>json("$.items[0].policyName")).isEqualTo("Theo buổi 150k");
		assertThat(created.<String>json("$.items[0].description")).isEqualTo("Toán — 2 buổi × 150.000đ");
		assertThat(created.<List<Object>>json("$.warnings")).isEmpty();

		// Bình: có mặt 1, vắng có phép 1, vắng không phép 1 → 2 buổi tính phí.
		assertThat(ownerA.post(drafts(), draft(f.binh)).<Object>json("$.total")).isEqualTo("300000");

		Response fetched = ownerA.get(invoices() + "/" + created.json("$.id"));
		assertThat(fetched.status()).isEqualTo(200);
		assertThat(fetched.<Object>json("$.total")).isEqualTo("300000");
		assertThat(fetched.<List<Object>>json("$.items")).hasSize(1);
	}

	@Test
	@DisplayName("BR-005: đổi chính sách giữa kỳ tách dòng, mỗi dòng giữ mức giá của thời điểm; lưu trữ chính sách cũ không làm đổi kết quả")
	void shouldSplitLinesByPolicyEffectiveOnSessionDate() throws Exception {
		Fixture f = fixture();
		String newer = ownerA.post(policies(), policy("Giá mới", "PER_SESSION", "200000")).json("$.id");
		assertThat(ownerA.post(assignments(f.classId, f.binhEnrollment), "{\"feePolicyId\":\"" + newer + "\",\"effectiveFrom\":\"" + PERIOD.atDay(15) + "\"}").status()).isEqualTo(201);

		// Bình: buổi ngày 5 có mặt (giá cũ 150k), ngày 19 vắng không phép (giá mới 200k).
		Response response = ownerA.post(drafts(), draft(f.binh));
		assertThat(response.<Object>json("$.total")).isEqualTo("350000");
		assertThat(response.<List<Object>>json("$.items[*].unitAmount")).containsExactly("150000", "200000");
		assertThat(response.<List<Object>>json("$.items[*].policyName")).containsExactly("Theo buổi 150k", "Giá mới");

		ownerA.post(policies() + "/" + f.policyId + "/archive", "{}");
		assertThat(ownerA.post(drafts(), draft(f.binh)).<Object>json("$.total")).isEqualTo("350000");
	}

	@Test
	@DisplayName("Chính sách theo tháng: một dòng cho ghi danh có hiệu lực trong kỳ, không phụ thuộc số buổi")
	void shouldChargeMonthlyPolicyOnce() throws Exception {
		Fixture f = fixture();
		String monthly = ownerA.post(policies(), policy("Tháng 1,2 triệu", "MONTHLY", "1200000")).json("$.id");
		String classId = activeClass("Văn");
		String chi = enroll(classId, student("Chi"), PERIOD.atDay(1));
		String studentChi = ownerA.get(base(a) + "/students?q=Chi").json("$.items[0].id");
		assertThat(ownerA.post(assignments(classId, chi), "{\"feePolicyId\":\"" + monthly + "\",\"effectiveFrom\":\"" + PERIOD.atDay(1) + "\"}").status()).isEqualTo(201);

		Response response = ownerA.post(drafts(), draft(studentChi));
		assertThat(response.status()).isEqualTo(201);
		assertThat(response.<Object>json("$.total")).isEqualTo("1200000");
		assertThat(response.<String>json("$.items[0].type")).isEqualTo("MONTHLY_FEE");
		assertThat(response.<Integer>json("$.items[0].quantity")).isEqualTo(1);
		assertThat(response.<String>json("$.items[0].description")).isEqualTo("Văn — học phí tháng " + PERIOD.getMonthValue() + "/" + PERIOD.getYear());
		assertThat(f.an).isNotBlank();
	}

	@Test
	@DisplayName("FIN-002 / BR-006: tạo lại cùng kỳ không sinh bản trùng — 201 lần đầu, 200 sau đó, cùng id; tính lại theo dữ kiện mới")
	void shouldBeIdempotentAndRecalculate() throws Exception {
		Fixture f = fixture();
		Response first = ownerA.post(drafts(), draft(f.an));
		Response again = ownerA.post(drafts(), draft(f.an));
		assertThat(first.status()).isEqualTo(201);
		assertThat(again.status()).isEqualTo(200);
		assertThat(again.<String>json("$.id")).isEqualTo(first.<String>json("$.id"));
		assertThat(rowCount("invoices")).isEqualTo(1);
		assertThat(rowCount("invoice_items")).isEqualTo(1);

		// Điều chỉnh điểm danh sau chốt rồi tạo lại: nháp được tính lại, vẫn một hóa đơn.
		String adjust = "{\"reason\":\"Sửa nhầm\",\"marks\":[{\"enrollmentId\":\"" + f.anEnrollment + "\",\"status\":\"PRESENT\"}]}";
		assertThat(ownerA.post(attendanceUrl(f, f.sessions.get(2)) + "/adjust", adjust).status()).isEqualTo(200);
		Response recalculated = ownerA.post(drafts(), draft(f.an));
		assertThat(recalculated.status()).isEqualTo(200);
		assertThat(recalculated.<Object>json("$.total")).isEqualTo("450000");
		assertThat(recalculated.<Integer>json("$.items[0].quantity")).isEqualTo(3);
		assertThat(rowCount("invoices")).isEqualTo(1);
		assertThat(rowCount("invoice_items")).isEqualTo(1);
		assertThat(auditActions()).contains("invoice.draft_created", "invoice.draft_recalculated");
	}

	@Test
	@DisplayName("Hai yêu cầu tạo nháp đồng thời cho cùng học viên và kỳ: một hóa đơn duy nhất")
	void shouldCreateOnlyOneInvoiceConcurrently() throws Exception {
		Fixture f = fixture();
		TestHttpClient client1 = loggedIn("chu.a@example.com");
		TestHttpClient client2 = loggedIn("chu.a@example.com");
		ExecutorService pool = Executors.newFixedThreadPool(2);
		try {
			List<Callable<Integer>> calls = List.of(() -> client1.post(drafts(), draft(f.an)).status(), () -> client2.post(drafts(), draft(f.an)).status());
			List<Integer> statuses = new ArrayList<>();
			for (Future<Integer> result : pool.invokeAll(calls)) {
				statuses.add(result.get());
			}
			assertThat(statuses).containsExactlyInAnyOrder(201, 200);
			assertThat(rowCount("invoices")).isEqualTo(1);
			assertThat(rowCount("invoice_items")).isEqualTo(1);
		}
		finally {
			pool.shutdownNow();
		}
	}

	@Test
	@DisplayName("Không có gì để tính: học viên chưa có buổi chốt hoặc chưa có chính sách → 409 NOTHING_TO_BILL, không tạo hóa đơn rỗng")
	void shouldRejectEmptyDraft() throws Exception {
		Fixture f = fixture();
		String classId = activeClass("Văn");
		String studentId = student("Chi");
		enroll(classId, studentId, PERIOD.atDay(1));
		Response noPolicy = ownerA.post(drafts(), draft(studentId));
		assertThat(noPolicy.status()).isEqualTo(409);
		assertThat(noPolicy.<String>json("$.code")).isEqualTo("NOTHING_TO_BILL");
		String noEnrollment = student("Dũng");
		assertThat(ownerA.post(drafts(), draft(noEnrollment)).<String>json("$.code")).isEqualTo("NOTHING_TO_BILL");
		assertThat(ownerA.post(drafts(), draftFor(f.an, PERIOD.minusMonths(3))).<String>json("$.code")).isEqualTo("NOTHING_TO_BILL");
		assertThat(rowCount("invoices")).isZero();
	}

	@Test
	@DisplayName("Cảnh báo: buổi đã diễn ra nhưng chưa chốt không được tính và được báo; ghi danh chưa có chính sách được báo")
	void shouldWarnAboutUnclosedSessionsAndMissingPolicy() throws Exception {
		Fixture f = fixture();
		String open = ownerA.post(sessions(f.classId), session(PERIOD.atDay(25))).json("$.id");
		assertThat(open).isNotBlank();
		Response response = ownerA.post(drafts(), draft(f.an));
		assertThat(response.<Object>json("$.total")).isEqualTo("300000");
		assertThat(response.<List<String>>json("$.warnings[*].code")).containsExactly("UNCLOSED_SESSIONS");
		assertThat(response.<Integer>json("$.warnings[0].count")).isEqualTo(1);

		String classId = activeClass("Anh");
		String enrollment = enroll(classId, f.an, PERIOD.atDay(1));
		Response withMissing = ownerA.post(drafts(), draft(f.an));
		assertThat(withMissing.<List<String>>json("$.warnings[*].code")).contains("ENROLLMENT_WITHOUT_FEE_POLICY", "UNCLOSED_SESSIONS");
		assertThat(withMissing.<Object>json("$.total")).isEqualTo("300000");
		assertThat(enrollment).isNotBlank();
	}

	@Test
	@DisplayName("Kiểm tra đầu vào: kỳ sai định dạng/tương lai, thiếu trường, học viên không tồn tại")
	void shouldValidateRequest() throws Exception {
		Fixture f = fixture();
		for (String period : List.of("2026-13", "2026-1", "26-01", "abc", "2026-00", "")) {
			assertThat(ownerA.post(drafts(), "{\"studentId\":\"" + f.an + "\",\"period\":\"" + period + "\"}").status()).as(period).isEqualTo(400);
		}
		assertThat(ownerA.post(drafts(), draftFor(f.an, YearMonth.from(TODAY).plusMonths(1))).status()).isEqualTo(400);
		assertThat(ownerA.post(drafts(), "{\"period\":\"" + PERIOD + "\"}").status()).isEqualTo(400);
		assertThat(ownerA.post(drafts(), "{\"studentId\":\"" + f.an + "\"}").status()).isEqualTo(400);
		assertThat(ownerA.post(drafts(), draft(UUID.randomUUID().toString())).status()).isEqualTo(404);
		assertThat(ownerA.get(invoices() + "?period=2026-99").status()).isEqualTo(400);
		assertThat(ownerA.get(invoices() + "?status=KHAC").status()).isEqualTo(400);
		assertThat(ownerA.get(invoices() + "?size=101").status()).isEqualTo(400);
		assertThat(ownerA.post(batch(), "{\"period\":\"bad\"}").status()).isEqualTo(400);
	}

	@Test
	@DisplayName("Lập hàng loạt: tạo/tính lại nháp cho mọi học viên có ghi danh trong kỳ; bỏ qua học viên không có gì để tính; lọc theo lớp")
	void shouldCreateBatchDrafts() throws Exception {
		Fixture f = fixture();
		String otherClass = activeClass("Văn");
		enroll(otherClass, student("Chi"), PERIOD.atDay(1));

		Response first = ownerA.post(batch(), "{\"period\":\"" + PERIOD + "\"}");
		assertThat(first.status()).isEqualTo(200);
		assertThat(first.<Integer>json("$.created")).isEqualTo(2);
		assertThat(first.<Integer>json("$.refreshed")).isZero();
		assertThat(first.<Integer>json("$.skippedEmpty")).isEqualTo(1);
		assertThat(first.<Integer>json("$.skippedIssued")).isZero();

		Response second = ownerA.post(batch(), "{\"period\":\"" + PERIOD + "\"}");
		assertThat(second.<Integer>json("$.created")).isZero();
		assertThat(second.<Integer>json("$.refreshed")).isEqualTo(2);
		assertThat(rowCount("invoices")).isEqualTo(2);

		Response filtered = ownerA.post(batch(), "{\"period\":\"" + PERIOD + "\",\"classId\":\"" + otherClass + "\"}");
		assertThat(filtered.<Integer>json("$.created")).isZero();
		assertThat(filtered.<Integer>json("$.skippedEmpty")).isEqualTo(1);
		assertThat(f.classId).isNotBlank();
	}

	@Test
	@DisplayName("Hủy nháp: chuyển VOID kèm lý do và audit; tạo lại được nháp mới; không hủy được hóa đơn đã phát hành; hóa đơn phát hành không bị tính lại")
	void shouldDiscardDraftAndProtectIssued() throws Exception {
		Fixture f = fixture();
		String id = ownerA.post(drafts(), draft(f.an)).json("$.id");
		Response discarded = ownerA.post(invoices() + "/" + id + "/discard", "{\"reason\":\"Tạo nhầm\"}");
		assertThat(discarded.status()).isEqualTo(200);
		assertThat(discarded.<String>json("$.status")).isEqualTo("VOID");
		assertThat(ownerA.post(invoices() + "/" + id + "/discard", "{}").status()).isEqualTo(409);
		assertThat(ownerA.post(invoices() + "/" + UUID.randomUUID() + "/discard", "{}").status()).isEqualTo(404);
		assertThat(ownerA.post(invoices() + "/" + id + "/discard", "{\"reason\":\"" + "x".repeat(501) + "\"}").status()).isEqualTo(400);

		Response again = ownerA.post(drafts(), draft(f.an));
		assertThat(again.status()).isEqualTo(201);
		assertThat(again.<String>json("$.id")).isNotEqualTo(id);
		assertThat(rowCount("invoices")).isEqualTo(2);
		assertThat(ownerA.get(invoices() + "?studentId=" + f.an + "&status=VOID").<Integer>json("$.totalItems")).isEqualTo(1);

		// Mô phỏng phát hành (TASK-021 sẽ làm qua API): đánh số rồi ISSUED.
		String second = again.json("$.id");
		TestPostgres.execute("UPDATE \"" + a.schema() + "\".invoices SET status = 'ISSUED', invoice_number = 'HD-0001', issued_at = now(), issued_by = '" + UUID.randomUUID()
				+ "' WHERE id = '" + second + "'");
		assertThat(ownerA.post(drafts(), draft(f.an)).status()).isEqualTo(409);
		assertThat(ownerA.post(invoices() + "/" + second + "/discard", "{}").status()).isEqualTo(409);
		Response batch = ownerA.post(batch(), "{\"period\":\"" + PERIOD + "\"}");
		assertThat(batch.<Integer>json("$.skippedIssued")).isEqualTo(1);
		assertThat(ownerA.get(invoices() + "/" + second).<String>json("$.invoiceNumber")).isEqualTo("HD-0001");
		assertThat(auditActions()).contains("invoice.draft_discarded");
	}

	@Test
	@DisplayName("Danh sách: lọc theo học viên, kỳ, trạng thái; sắp xếp kỳ mới trước; phân trang")
	void shouldListAndFilter() throws Exception {
		Fixture f = fixture();
		ownerA.post(drafts(), draft(f.an));
		ownerA.post(drafts(), draft(f.binh));
		assertThat(ownerA.get(invoices()).<Integer>json("$.totalItems")).isEqualTo(2);
		assertThat(ownerA.get(invoices() + "?studentId=" + f.an).<List<String>>json("$.items[*].studentName")).containsExactly("An");
		assertThat(ownerA.get(invoices() + "?period=" + PERIOD).<Integer>json("$.totalItems")).isEqualTo(2);
		assertThat(ownerA.get(invoices() + "?period=" + PERIOD.minusMonths(1)).<Integer>json("$.totalItems")).isZero();
		assertThat(ownerA.get(invoices() + "?status=DRAFT").<Integer>json("$.totalItems")).isEqualTo(2);
		assertThat(ownerA.get(invoices() + "?status=ISSUED").<Integer>json("$.totalItems")).isZero();
		assertThat(ownerA.get(invoices() + "?size=1&page=1").<List<Object>>json("$.items")).hasSize(1);
		assertThat(ownerA.get(invoices() + "?size=1&page=1").<Object>json("$.items[0].total")).isEqualTo("300000");
	}

	@Test
	@DisplayName("Quyền: chủ/kế toán lập nháp; quản lý chỉ xem; giáo viên không có quyền tài chính; chưa đăng nhập 401")
	void shouldEnforceRoles() throws Exception {
		Fixture f = fixture();
		String id = ownerA.post(drafts(), draft(f.an)).json("$.id");
		grant(a, "kt@example.com", TenantRole.ACCOUNTANT);
		grant(a, "ql@example.com", TenantRole.MANAGER);
		grant(a, "gv@example.com", TenantRole.TEACHER);
		TestHttpClient accountant = loggedIn("kt@example.com");
		TestHttpClient manager = loggedIn("ql@example.com");
		TestHttpClient teacher = loggedIn("gv@example.com");

		assertThat(accountant.post(drafts(), draft(f.binh)).status()).isEqualTo(201);
		assertThat(accountant.post(batch(), "{\"period\":\"" + PERIOD + "\"}").status()).isEqualTo(200);
		assertThat(accountant.get(invoices() + "/" + id).status()).isEqualTo(200);
		assertThat(manager.get(invoices()).status()).isEqualTo(200);
		assertThat(manager.get(invoices() + "/" + id).status()).isEqualTo(200);
		assertThat(manager.post(drafts(), draft(f.an)).status()).isEqualTo(403);
		assertThat(manager.post(batch(), "{\"period\":\"" + PERIOD + "\"}").status()).isEqualTo(403);
		assertThat(manager.post(invoices() + "/" + id + "/discard", "{}").status()).isEqualTo(403);
		assertThat(teacher.get(invoices()).status()).isEqualTo(403);
		assertThat(teacher.get(invoices() + "/" + id).status()).isEqualTo(403);
		assertThat(teacher.post(drafts(), draft(f.an)).status()).isEqualTo(403);
		TestHttpClient anonymous = new TestHttpClient(port);
		assertThat(anonymous.get(invoices()).status()).isEqualTo(401);
	}

	@Test
	@DisplayName("Cách ly tenant: không đọc/hủy hóa đơn hay lập nháp cho học viên của tổ chức khác dù biết id")
	void shouldIsolateTenants() throws Exception {
		Fixture f = fixture();
		String id = ownerA.post(drafts(), draft(f.an)).json("$.id");
		TestHttpClient ownerB = loggedIn("chu.b@example.com");
		String bInvoices = "/api/v1/tenants/" + b.id() + "/invoices";
		assertThat(ownerB.get(bInvoices + "/" + id).status()).isEqualTo(404);
		assertThat(ownerB.post(bInvoices + "/" + id + "/discard", "{}").status()).isEqualTo(404);
		assertThat(ownerB.post(bInvoices + "/drafts", draft(f.an)).status()).isEqualTo(404);
		assertThat(ownerB.get(bInvoices).<Integer>json("$.totalItems")).isZero();
		assertThat(ownerB.post(bInvoices + "/drafts/batch", "{\"period\":\"" + PERIOD + "\"}").<Integer>json("$.created")).isZero();
		assertThat(ownerA.get(invoices() + "/" + id).status()).isEqualTo(200);
		assertThat(ownerA.get("/api/v1/tenants/" + b.id() + "/invoices/" + id).status()).isEqualTo(404);
	}

	@Test
	@DisplayName("DB tự bảo vệ: hóa đơn sống trùng học viên/kỳ, kỳ không phải ngày 1, nháp có số, dòng sai số học, số lượng/đơn giá không dương")
	void shouldEnforceConstraintsInDatabase() throws Exception {
		Fixture f = fixture();
		String schema = "\"" + a.schema() + "\"";
		String id = ownerA.post(drafts(), draft(f.an)).json("$.id");
		String insert = "INSERT INTO " + schema + ".invoices (student_id, period_start, status, invoice_number, created_by) VALUES ('" + f.an + "', %s, %s, '" + UUID.randomUUID()
				+ "')";
		assertSqlRejected("INSERT INTO " + schema + ".invoices (student_id, period_start, created_by) VALUES ('" + f.an + "', '" + PERIOD.atDay(1) + "', '" + UUID.randomUUID() + "')");
		assertSqlRejected("INSERT INTO " + schema + ".invoices (student_id, period_start, created_by) VALUES ('" + f.an + "', '" + PERIOD.atDay(2) + "', '" + UUID.randomUUID() + "')");
		assertSqlRejected("UPDATE " + schema + ".invoices SET invoice_number = 'HD-1' WHERE id = '" + id + "'");
		assertSqlRejected("UPDATE " + schema + ".invoices SET total = -1 WHERE id = '" + id + "'");
		assertSqlRejected("UPDATE " + schema + ".invoices SET status = 'KHAC' WHERE id = '" + id + "'");
		assertSqlRejected("UPDATE " + schema + ".invoices SET currency = 'USD' WHERE id = '" + id + "'");
		String item = "INSERT INTO " + schema + ".invoice_items (invoice_id, sort_order, item_type, enrollment_id, class_id, class_name, fee_policy_id, policy_name, description, quantity, unit_amount, amount)"
				+ " SELECT invoice_id, 9, item_type, enrollment_id, class_id, class_name, fee_policy_id, policy_name, description, %s FROM " + schema + ".invoice_items WHERE invoice_id = '" + id + "'";
		assertSqlRejected(String.format(item, "2, 150000, 999"));
		assertSqlRejected(String.format(item, "0, 150000, 0"));
		assertSqlRejected(String.format(item, "1, 0, 0"));
		TestPostgres.execute(String.format(item, "2, 150000, 300000"));
		assertThat(insert).isNotBlank();
	}

	// ---------- Hỗ trợ ----------

	/** Lớp Toán ACTIVE, chính sách 150k/buổi, ba buổi ngày 5/12/19 của kỳ trước đã điểm danh và chốt. An: có mặt, đi muộn, vắng có phép; Bình: có mặt, vắng có phép, vắng không phép. */
	private final class Fixture {

		final String classId;
		final String policyId;
		final String an;
		final String binh;
		final String anEnrollment;
		final String binhEnrollment;
		final List<String> sessions = new ArrayList<>();

		Fixture() throws Exception {
			classId = activeClass("Toán");
			policyId = ownerA.post(policies(), policy("Theo buổi 150k", "PER_SESSION", "150000")).json("$.id");
			an = student("An");
			binh = student("Bình");
			anEnrollment = enroll(classId, an, PERIOD.atDay(1));
			binhEnrollment = enroll(classId, binh, PERIOD.atDay(1));
			for (String enrollment : List.of(anEnrollment, binhEnrollment)) {
				assertThat(ownerA.post(assignments(classId, enrollment), "{\"feePolicyId\":\"" + policyId + "\",\"effectiveFrom\":\"" + PERIOD.atDay(1) + "\"}").status()).isEqualTo(201);
			}
			String[][] marks = { { "PRESENT", "PRESENT" }, { "LATE", "ABSENT_EXCUSED" }, { "ABSENT_EXCUSED", "ABSENT_UNEXCUSED" } };
			int[] days = { 5, 12, 19 };
			for (int i = 0; i < days.length; i++) {
				String sessionId = ownerA.post(InvoiceApiIT.this.sessions(classId), session(PERIOD.atDay(days[i]))).json("$.id");
				sessions.add(sessionId);
				String body = "{\"marks\":[{\"enrollmentId\":\"" + anEnrollment + "\",\"status\":\"" + marks[i][0] + "\"},{\"enrollmentId\":\"" + binhEnrollment + "\",\"status\":\""
						+ marks[i][1] + "\"}]}";
				assertThat(ownerA.put(attendanceUrl(this, sessionId), body).status()).isEqualTo(200);
				assertThat(ownerA.post(attendanceUrl(this, sessionId).replace("/attendance", "/complete"), "{}").status()).isEqualTo(200);
			}
		}

	}

	private Fixture fixture() throws Exception {
		return new Fixture();
	}

	private String attendanceUrl(Fixture f, String sessionId) {
		return sessions(f.classId) + "/" + sessionId + "/attendance";
	}

	private static String draft(String studentId) {
		return draftFor(studentId, PERIOD);
	}

	private static String draftFor(String studentId, YearMonth period) {
		return "{\"studentId\":\"" + studentId + "\",\"period\":\"" + period + "\"}";
	}

	private static String policy(String name, String type, String amount) {
		return "{\"name\":\"" + name + "\",\"type\":\"" + type + "\",\"amount\":\"" + amount + "\"}";
	}

	private static String session(LocalDate date) {
		return "{\"date\":\"" + date + "\",\"startTime\":\"18:00\",\"endTime\":\"19:00\"}";
	}

	private String assignments(String classId, String enrollmentId) {
		return classes() + "/" + classId + "/enrollments/" + enrollmentId + "/fee-policies";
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

	private int rowCount(String table) throws SQLException {
		return ((Number) TestPostgres.scalar("SELECT count(*) FROM \"" + a.schema() + "\"." + table)).intValue();
	}

	private void assertSqlRejected(String sql) {
		assertThatThrownBy(() -> TestPostgres.execute(sql)).as(sql).isInstanceOf(SQLException.class);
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

	private String sessions(String classId) {
		return classes() + "/" + classId + "/sessions";
	}

	private String policies() {
		return base(a) + "/fee-policies";
	}

	private String invoices() {
		return base(a) + "/invoices";
	}

	private String drafts() {
		return invoices() + "/drafts";
	}

	private String batch() {
		return invoices() + "/drafts/batch";
	}

}
