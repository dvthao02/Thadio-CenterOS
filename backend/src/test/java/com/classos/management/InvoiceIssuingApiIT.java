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

/** TASK-021 (FIN-004, BR-008): phát hành và đánh số hóa đơn, bất biến sau phát hành, điều chỉnh/hủy có lý do và audit. */
class InvoiceIssuingApiIT extends AbstractTenantIT {

	private static final String PASSWORD = "mat-khau-dung-123";
	private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
	private static final YearMonth PERIOD = YearMonth.now(ZONE).minusMonths(1);
	private static final int YEAR = LocalDate.now(ZONE).getYear();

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
	@DisplayName("Phát hành: đánh số tăng dần theo năm không hở, chốt snapshot, phải thu = tổng; ghi audit")
	void shouldIssueAndNumberInvoices() throws Exception {
		Fixture f = fixture();
		Response draftAn = ownerA.post(drafts(), draft(f.an));
		Response draftBinh = ownerA.post(drafts(), draft(f.binh));

		Response issued = ownerA.post(invoices() + "/" + draftAn.json("$.id") + "/issue", issueBody(draftAn));
		assertThat(issued.status()).isEqualTo(200);
		assertThat(issued.<String>json("$.status")).isEqualTo("ISSUED");
		assertThat(issued.<String>json("$.invoiceNumber")).isEqualTo(String.format("HD-%d-000001", YEAR));
		assertThat((Object) issued.json("$.issuedAt")).isNotNull();
		assertThat(issued.<Object>json("$.total")).isEqualTo("300000");
		assertThat(issued.<Object>json("$.adjustmentsTotal")).isEqualTo("0");
		assertThat(issued.<Object>json("$.payableTotal")).isEqualTo("300000");
		assertThat(issued.<List<Object>>json("$.items")).hasSize(1);
		assertThat(issued.<Integer>json("$.version")).isGreaterThan(draftAn.<Integer>json("$.version"));

		Response second = ownerA.post(invoices() + "/" + draftBinh.json("$.id") + "/issue", issueBody(draftBinh));
		assertThat(second.<String>json("$.invoiceNumber")).isEqualTo(String.format("HD-%d-000002", YEAR));
		assertThat(ownerA.get(invoices() + "?status=ISSUED").<Integer>json("$.totalItems")).isEqualTo(2);
		assertThat(ownerA.get(invoices() + "?status=ISSUED").<List<String>>json("$.items[*].invoiceNumber")).containsExactlyInAnyOrder(String.format("HD-%d-000001", YEAR),
				String.format("HD-%d-000002", YEAR));
		assertThat(auditActions()).contains("invoice.issued");
		assertThat(auditNewValue("invoice.issued")).isIn(String.format("HD-%d-000001:300000", YEAR), String.format("HD-%d-000002:300000", YEAR));
	}

	@Test
	@DisplayName("Điều kiện phát hành: cần version đúng, chỉ nháp, kỳ đã kết thúc, có khoản phí, không lệch dữ kiện; cảnh báo cần xác nhận")
	void shouldValidateIssuing() throws Exception {
		Fixture f = fixture();
		Response draft = ownerA.post(drafts(), draft(f.an));
		String id = draft.json("$.id");
		String url = invoices() + "/" + id + "/issue";

		assertThat(ownerA.post(url, "{}").status()).isEqualTo(400);
		assertThat(ownerA.post(url, "{\"version\":" + (draft.<Integer>json("$.version") + 5) + "}").status()).isEqualTo(409);
		assertThat(ownerA.post(invoices() + "/" + UUID.randomUUID() + "/issue", issueBody(draft)).status()).isEqualTo(404);

		// Buổi đã qua nhưng chưa chốt → cảnh báo; phải xác nhận mới phát hành.
		ownerA.post(sessions(f.classId), session(PERIOD.atDay(25)));
		Response withWarning = ownerA.post(drafts(), draft(f.an));
		assertThat(withWarning.<List<String>>json("$.warnings[*].code")).containsExactly("UNCLOSED_SESSIONS");
		Response refused = ownerA.post(url, issueBody(withWarning));
		assertThat(refused.status()).isEqualTo(409);
		assertThat(refused.<String>json("$.detail")).contains("UNCLOSED_SESSIONS");
		assertThat(ownerA.get(invoices() + "/" + id).<String>json("$.status")).isEqualTo("DRAFT");
		assertThat(ownerA.post(url, "{\"version\":" + withWarning.<Integer>json("$.version") + ",\"acceptWarnings\":true}").status()).isEqualTo(200);
		assertThat(ownerA.post(url, issueBody(withWarning)).status()).isEqualTo(409);

		// Kỳ hiện tại chưa kết thúc.
		String other = student("Chi");
		String currentPeriodInvoice = UUID.randomUUID().toString();
		TestPostgres.execute("INSERT INTO \"" + a.schema() + "\".invoices (id, student_id, period_start, created_by) VALUES ('" + currentPeriodInvoice + "', '" + other + "', '"
				+ YearMonth.now(ZONE).atDay(1) + "', '" + UUID.randomUUID() + "')");
		Response early = ownerA.post(invoices() + "/" + currentPeriodInvoice + "/issue", "{\"version\":0}");
		assertThat(early.status()).isEqualTo(409);
		assertThat(early.<String>json("$.detail")).contains("chưa kết thúc");
	}

	@Test
	@DisplayName("Nháp lệch dữ kiện: điểm danh đổi sau lần tính thì không phát hành được cho tới khi tính lại nháp")
	void shouldRefuseStaleDraft() throws Exception {
		Fixture f = fixture();
		Response draft = ownerA.post(drafts(), draft(f.an));
		String adjust = "{\"reason\":\"Sửa nhầm\",\"marks\":[{\"enrollmentId\":\"" + f.anEnrollment + "\",\"status\":\"PRESENT\"}]}";
		assertThat(ownerA.post(attendanceUrl(f, f.sessions.get(2)) + "/adjust", adjust).status()).isEqualTo(200);

		String url = invoices() + "/" + draft.json("$.id") + "/issue";
		Response stale = ownerA.post(url, issueBody(draft));
		assertThat(stale.status()).isEqualTo(409);
		assertThat(stale.<String>json("$.detail")).contains("tính lại nháp");

		Response refreshed = ownerA.post(drafts(), draft(f.an));
		assertThat(refreshed.<Object>json("$.total")).isEqualTo("450000");
		Response issued = ownerA.post(url, issueBody(refreshed));
		assertThat(issued.status()).isEqualTo(200);
		assertThat(issued.<Object>json("$.total")).isEqualTo("450000");
	}

	@Test
	@DisplayName("FIN-004: sau phát hành DB chặn sửa tổng/số/kỳ, sửa-xóa-thêm dòng, đưa về nháp, xóa hóa đơn; hóa đơn hủy không sửa được")
	void shouldKeepIssuedInvoiceImmutable() throws Exception {
		Fixture f = fixture();
		Response draft = ownerA.post(drafts(), draft(f.an));
		String id = draft.json("$.id");
		ownerA.post(invoices() + "/" + id + "/issue", issueBody(draft));
		String schema = "\"" + a.schema() + "\"";

		for (String sql : List.of(
				"UPDATE " + schema + ".invoices SET total = 1 WHERE id = '" + id + "'",
				"UPDATE " + schema + ".invoices SET invoice_number = 'HD-X' WHERE id = '" + id + "'",
				"UPDATE " + schema + ".invoices SET period_start = '" + PERIOD.minusMonths(1).atDay(1) + "' WHERE id = '" + id + "'",
				"UPDATE " + schema + ".invoices SET student_id = '" + f.binh + "' WHERE id = '" + id + "'",
				"UPDATE " + schema + ".invoices SET status = 'DRAFT', invoice_number = NULL, issued_at = NULL WHERE id = '" + id + "'",
				"UPDATE " + schema + ".invoices SET status = 'VOID', voided_at = now() WHERE id = '" + id + "'",
				"UPDATE " + schema + ".invoice_items SET quantity = 3, amount = 450000 WHERE invoice_id = '" + id + "'",
				"UPDATE " + schema + ".invoice_items SET description = 'sửa' WHERE invoice_id = '" + id + "'",
				"DELETE FROM " + schema + ".invoice_items WHERE invoice_id = '" + id + "'")) {
			assertSqlRejected(sql);
		}
		assertSqlRejected("INSERT INTO " + schema + ".invoice_items (invoice_id, sort_order, item_type, enrollment_id, class_id, class_name, fee_policy_id, policy_name, description, quantity, unit_amount, amount)"
				+ " SELECT invoice_id, 9, item_type, enrollment_id, class_id, class_name, fee_policy_id, policy_name, description, 1, 150000, 150000 FROM " + schema
				+ ".invoice_items WHERE invoice_id = '" + id + "'");
		assertTenantRoleRejected("DELETE FROM invoices WHERE id = '" + id + "'");
		assertThat(ownerA.get(invoices() + "/" + id).<Object>json("$.total")).isEqualTo("300000");

		// Hủy hợp lệ rồi thì hóa đơn bất biến hoàn toàn.
		assertThat(ownerA.post(invoices() + "/" + id + "/void", "{\"reason\":\"Lập nhầm\"}").status()).isEqualTo(200);
		assertSqlRejected("UPDATE " + schema + ".invoices SET void_reason = 'sửa lý do' WHERE id = '" + id + "'");
		assertSqlRejected("UPDATE " + schema + ".invoices SET status = 'ISSUED' WHERE id = '" + id + "'");
		// Hủy bằng SQL thiếu lý do bị chặn ở hóa đơn đã phát hành khác.
		Response draft2 = ownerA.post(drafts(), draft(f.an));
		String id2 = draft2.json("$.id");
		ownerA.post(invoices() + "/" + id2 + "/issue", issueBody(draft2));
		assertSqlRejected("UPDATE " + schema + ".invoices SET status = 'VOID', voided_at = now() WHERE id = '" + id2 + "'");
		assertSqlRejected("UPDATE " + schema + ".invoices SET status = 'VOID', voided_at = now(), void_reason = '  ' WHERE id = '" + id2 + "'");
	}

	@Test
	@DisplayName("Điều chỉnh: dòng điều chỉnh có dấu và lý do, tổng gốc giữ nguyên, phải thu không âm; chỉ hóa đơn đã phát hành; ghi audit; chỉ thêm, không sửa/xóa")
	void shouldAdjustIssuedInvoice() throws Exception {
		Fixture f = fixture();
		Response draft = ownerA.post(drafts(), draft(f.an));
		String id = draft.json("$.id");
		String url = invoices() + "/" + id + "/adjustments";
		assertThat(ownerA.post(url, "{\"amount\":\"-1000\",\"reason\":\"Chưa phát hành\"}").status()).isEqualTo(409);

		Response issued = ownerA.post(invoices() + "/" + id + "/issue", issueBody(draft));
		Response adjusted = ownerA.post(url, "{\"amount\":\"-50000\",\"reason\":\"Giảm giá buổi thử\"}");
		assertThat(adjusted.status()).isEqualTo(201);
		assertThat(adjusted.<Object>json("$.total")).isEqualTo("300000");
		assertThat(adjusted.<Object>json("$.adjustmentsTotal")).isEqualTo("-50000");
		assertThat(adjusted.<Object>json("$.payableTotal")).isEqualTo("250000");
		assertThat(adjusted.<Integer>json("$.version")).isGreaterThan(issued.<Integer>json("$.version"));
		assertThat(adjusted.<List<Object>>json("$.adjustments[*].amount")).containsExactly("-50000");
		assertThat(adjusted.<List<String>>json("$.adjustments[*].reason")).containsExactly("Giảm giá buổi thử");

		assertThat(ownerA.post(url, "{\"amount\":\"+20000\",\"reason\":\"Phụ thu tài liệu\"}").<Object>json("$.payableTotal")).isEqualTo("270000");
		assertThat(ownerA.get(invoices() + "/" + id).<List<Object>>json("$.adjustments[*].amount")).containsExactly("-50000", "20000");
		assertThat(ownerA.get(invoices() + "?status=ISSUED").<Object>json("$.items[0].payableTotal")).isEqualTo("270000");

		for (String body : List.of("{\"amount\":\"0\",\"reason\":\"x\"}", "{\"amount\":\"1.5\",\"reason\":\"x\"}", "{\"amount\":\"abc\",\"reason\":\"x\"}",
				"{\"amount\":\"1000000001\",\"reason\":\"x\"}", "{\"amount\":\"-100\"}", "{\"amount\":\"-100\",\"reason\":\"  \"}", "{\"reason\":\"x\"}",
				"{\"amount\":\"-100\",\"reason\":\"" + "x".repeat(501) + "\"}")) {
			assertThat(ownerA.post(url, body).status()).as(body).isEqualTo(400);
		}
		assertThat(ownerA.post(url, "{\"amount\":\"-270001\",\"reason\":\"Quá tay\"}").status()).isEqualTo(409);
		assertThat(ownerA.post(url, "{\"amount\":\"-270000\",\"reason\":\"Miễn toàn bộ\"}").<Object>json("$.payableTotal")).isEqualTo("0");
		assertThat(ownerA.post(invoices() + "/" + UUID.randomUUID() + "/adjustments", "{\"amount\":\"1\",\"reason\":\"x\"}").status()).isEqualTo(404);

		assertThat(auditActions().stream().filter("invoice.adjusted"::equals).count()).isEqualTo(3);
		assertThat(auditNewValue("invoice.adjusted")).isEqualTo("250000");
		String schema = "\"" + a.schema() + "\"";
		assertTenantRoleRejected("UPDATE invoice_adjustments SET amount = 1 WHERE invoice_id = '" + id + "'");
		assertTenantRoleRejected("DELETE FROM invoice_adjustments WHERE invoice_id = '" + id + "'");
		assertSqlRejected("INSERT INTO " + schema + ".invoice_adjustments (invoice_id, amount, reason, created_by) VALUES ('" + id + "', 0, 'x', '" + UUID.randomUUID() + "')");
		assertSqlRejected("INSERT INTO " + schema + ".invoice_adjustments (invoice_id, amount, reason, created_by) VALUES ('" + id + "', 5, ' ', '" + UUID.randomUUID() + "')");
		assertSqlRejected("INSERT INTO " + schema + ".invoice_adjustments (invoice_id, amount, reason, created_by) VALUES ('" + id + "', -5, 'âm', '" + UUID.randomUUID() + "')");
	}

	@Test
	@DisplayName("Hủy hóa đơn đã phát hành: bắt buộc lý do, ghi audit, giữ số hóa đơn, kỳ được lập hóa đơn mới; nháp dùng discard")
	void shouldVoidIssuedInvoice() throws Exception {
		Fixture f = fixture();
		Response draft = ownerA.post(drafts(), draft(f.an));
		String id = draft.json("$.id");
		String url = invoices() + "/" + id + "/void";
		assertThat(ownerA.post(url, "{\"reason\":\"Chưa phát hành\"}").status()).isEqualTo(409);
		ownerA.post(invoices() + "/" + id + "/issue", issueBody(draft));

		assertThat(ownerA.post(url, "{}").status()).isEqualTo(400);
		assertThat(ownerA.post(url, "{\"reason\":\"  \"}").status()).isEqualTo(400);
		assertThat(ownerA.post(invoices() + "/" + id + "/discard", "{}").status()).isEqualTo(409);
		Response voided = ownerA.post(url, "{\"reason\":\"Sai học viên\"}");
		assertThat(voided.status()).isEqualTo(200);
		assertThat(voided.<String>json("$.status")).isEqualTo("VOID");
		assertThat(voided.<String>json("$.voidReason")).isEqualTo("Sai học viên");
		assertThat((Object) voided.json("$.voidedAt")).isNotNull();
		assertThat(voided.<String>json("$.invoiceNumber")).isEqualTo(String.format("HD-%d-000001", YEAR));
		assertThat(ownerA.post(url, "{\"reason\":\"Lần hai\"}").status()).isEqualTo(409);
		assertThat(ownerA.post(invoices() + "/" + id + "/adjustments", "{\"amount\":\"-1\",\"reason\":\"x\"}").status()).isEqualTo(409);
		assertThat(ownerA.post(invoices() + "/" + id + "/issue", issueBody(draft)).status()).isEqualTo(409);
		assertThat(auditActions()).contains("invoice.voided");

		Response again = ownerA.post(drafts(), draft(f.an));
		assertThat(again.status()).isEqualTo(201);
		Response reissued = ownerA.post(invoices() + "/" + again.json("$.id") + "/issue", issueBody(again));
		assertThat(reissued.<String>json("$.invoiceNumber")).isEqualTo(String.format("HD-%d-000002", YEAR));
	}

	@Test
	@DisplayName("Xem trước tính lại: so dữ kiện hiện tại với số đang có hiệu lực; điểm danh đổi sau phát hành → chênh lệch, điều chỉnh bù thì hết chênh lệch")
	void shouldPreviewRecalculationAfterIssue() throws Exception {
		Fixture f = fixture();
		Response draft = ownerA.post(drafts(), draft(f.an));
		String id = draft.json("$.id");
		Response same = ownerA.get(invoices() + "/" + id + "/recalculation");
		assertThat(same.status()).isEqualTo(200);
		assertThat(same.<Object>json("$.calculatedTotal")).isEqualTo("300000");
		assertThat(same.<Object>json("$.difference")).isEqualTo("0");
		ownerA.post(invoices() + "/" + id + "/issue", issueBody(draft));

		String adjust = "{\"reason\":\"Sửa sau chốt\",\"marks\":[{\"enrollmentId\":\"" + f.anEnrollment + "\",\"status\":\"PRESENT\"}]}";
		assertThat(ownerA.post(attendanceUrl(f, f.sessions.get(2)) + "/adjust", adjust).status()).isEqualTo(200);
		Response diff = ownerA.get(invoices() + "/" + id + "/recalculation");
		assertThat(diff.<Object>json("$.calculatedTotal")).isEqualTo("450000");
		assertThat(diff.<Object>json("$.currentTotal")).isEqualTo("300000");
		assertThat(diff.<Object>json("$.difference")).isEqualTo("150000");
		assertThat(diff.<Integer>json("$.items[0].quantity")).isEqualTo(3);
		// Hóa đơn đã phát hành không bị tính lại âm thầm.
		assertThat(ownerA.get(invoices() + "/" + id).<Object>json("$.total")).isEqualTo("300000");

		ownerA.post(invoices() + "/" + id + "/adjustments", "{\"amount\":\"150000\",\"reason\":\"Bù buổi sửa điểm danh\"}");
		assertThat(ownerA.get(invoices() + "/" + id + "/recalculation").<Object>json("$.difference")).isEqualTo("0");
		ownerA.post(invoices() + "/" + id + "/void", "{\"reason\":\"Hủy\"}");
		assertThat(ownerA.get(invoices() + "/" + id + "/recalculation").status()).isEqualTo(409);
		assertThat(ownerA.get(invoices() + "/" + UUID.randomUUID() + "/recalculation").status()).isEqualTo(404);
	}

	@Test
	@DisplayName("Đồng thời: hai yêu cầu phát hành cùng nháp chỉ một thành công; hai hóa đơn khác nhau phát hành cùng lúc nhận hai số khác nhau, liên tục")
	void shouldIssueSafelyUnderConcurrency() throws Exception {
		Fixture f = fixture();
		Response draftAn = ownerA.post(drafts(), draft(f.an));
		Response draftBinh = ownerA.post(drafts(), draft(f.binh));
		TestHttpClient client1 = loggedIn("chu.a@example.com");
		TestHttpClient client2 = loggedIn("chu.a@example.com");
		ExecutorService pool = Executors.newFixedThreadPool(2);
		try {
			String urlAn = invoices() + "/" + draftAn.json("$.id") + "/issue";
			List<Callable<Integer>> same = List.of(() -> client1.post(urlAn, issueBody(draftAn)).status(), () -> client2.post(urlAn, issueBody(draftAn)).status());
			assertThat(statuses(pool, same)).containsExactlyInAnyOrder(200, 409);
			assertThat(((Number) TestPostgres.scalar("SELECT last_number FROM \"" + a.schema() + "\".invoice_number_counters WHERE year = " + YEAR)).intValue()).isEqualTo(1);

			String urlBinh = invoices() + "/" + draftBinh.json("$.id") + "/issue";
			Response other = client1.post(urlBinh, issueBody(draftBinh));
			assertThat(other.<String>json("$.invoiceNumber")).isEqualTo(String.format("HD-%d-000002", YEAR));
			assertThat(((Number) TestPostgres.scalar("SELECT count(DISTINCT invoice_number) FROM \"" + a.schema() + "\".invoices WHERE status = 'ISSUED'")).intValue()).isEqualTo(2);
		}
		finally {
			pool.shutdownNow();
		}
	}

	@Test
	@DisplayName("Quyền: chủ/kế toán phát hành, điều chỉnh, hủy; quản lý chỉ xem và xem trước; giáo viên không có quyền tài chính")
	void shouldEnforceRoles() throws Exception {
		Fixture f = fixture();
		Response draft = ownerA.post(drafts(), draft(f.an));
		Response draftBinh = ownerA.post(drafts(), draft(f.binh));
		String id = draft.json("$.id");
		grant(a, "kt@example.com", TenantRole.ACCOUNTANT);
		grant(a, "ql@example.com", TenantRole.MANAGER);
		grant(a, "gv@example.com", TenantRole.TEACHER);
		TestHttpClient accountant = loggedIn("kt@example.com");
		TestHttpClient manager = loggedIn("ql@example.com");
		TestHttpClient teacher = loggedIn("gv@example.com");

		assertThat(manager.post(invoices() + "/" + id + "/issue", issueBody(draft)).status()).isEqualTo(403);
		assertThat(teacher.post(invoices() + "/" + id + "/issue", issueBody(draft)).status()).isEqualTo(403);
		assertThat(accountant.post(invoices() + "/" + id + "/issue", issueBody(draft)).status()).isEqualTo(200);
		assertThat(manager.post(invoices() + "/" + id + "/adjustments", "{\"amount\":\"-1\",\"reason\":\"x\"}").status()).isEqualTo(403);
		assertThat(manager.post(invoices() + "/" + id + "/void", "{\"reason\":\"x\"}").status()).isEqualTo(403);
		assertThat(teacher.post(invoices() + "/" + id + "/adjustments", "{\"amount\":\"-1\",\"reason\":\"x\"}").status()).isEqualTo(403);
		assertThat(manager.get(invoices() + "/" + id + "/recalculation").status()).isEqualTo(200);
		assertThat(teacher.get(invoices() + "/" + id + "/recalculation").status()).isEqualTo(403);
		assertThat(accountant.post(invoices() + "/" + id + "/adjustments", "{\"amount\":\"-1000\",\"reason\":\"Kế toán điều chỉnh\"}").status()).isEqualTo(201);
		assertThat(accountant.post(invoices() + "/" + draftBinh.json("$.id") + "/issue", issueBody(draftBinh)).status()).isEqualTo(200);
		assertThat(accountant.post(invoices() + "/" + draftBinh.json("$.id") + "/void", "{\"reason\":\"Kế toán hủy\"}").status()).isEqualTo(200);
		assertThat(new TestHttpClient(port).get(invoices() + "/" + id + "/recalculation").status()).isEqualTo(401);
	}

	@Test
	@DisplayName("Cách ly tenant: không phát hành/điều chỉnh/hủy/xem trước hóa đơn của tổ chức khác dù biết id")
	void shouldIsolateTenants() throws Exception {
		Fixture f = fixture();
		Response draft = ownerA.post(drafts(), draft(f.an));
		String id = draft.json("$.id");
		ownerA.post(invoices() + "/" + id + "/issue", issueBody(draft));
		TestHttpClient ownerB = loggedIn("chu.b@example.com");
		String bInvoices = "/api/v1/tenants/" + b.id() + "/invoices/" + id;
		assertThat(ownerB.post(bInvoices + "/issue", "{\"version\":0}").status()).isEqualTo(404);
		assertThat(ownerB.post(bInvoices + "/adjustments", "{\"amount\":\"-1\",\"reason\":\"x\"}").status()).isEqualTo(404);
		assertThat(ownerB.post(bInvoices + "/void", "{\"reason\":\"x\"}").status()).isEqualTo(404);
		assertThat(ownerB.get(bInvoices + "/recalculation").status()).isEqualTo(404);
		assertThat(ownerA.get(invoices() + "/" + id).<String>json("$.status")).isEqualTo("ISSUED");
		assertThat(ownerA.get(invoices() + "/" + id).<List<Object>>json("$.adjustments")).isEmpty();
	}

	@Test
	@DisplayName("Phát hành theo đợt: nháp đủ điều kiện được đánh số liên tục; nháp lệch version hoặc còn cảnh báo bị bỏ qua kèm lý do; gửi lại không phát hành trùng")
	void shouldIssueDraftsInBatch() throws Exception {
		Fixture f = fixture();
		Response an = ownerA.post(drafts(), draft(f.an));
		Response binh = ownerA.post(drafts(), draft(f.binh));
		String url = invoices() + "/issue-batch";

		Response stale = ownerA.post(url, "{\"invoices\":[" + batchItem(an, 0) + "," + batchItem(binh, 5) + "]}");
		assertThat(stale.status()).isEqualTo(200);
		assertThat(stale.<Integer>json("$.issued")).isEqualTo(1);
		assertThat(stale.<List<String>>json("$.skipped[*].studentName")).containsExactly("Bình");
		assertThat(stale.<List<Boolean>>json("$.skipped[*].needsConfirmation")).containsExactly(false);

		ownerA.post(sessions(f.classId), session(PERIOD.atDay(25)));
		Response warned = ownerA.post(drafts(), draft(f.binh));
		Response refused = ownerA.post(url, "{\"invoices\":[" + batchItem(an, 0) + "," + batchItem(warned, 0) + "]}");
		assertThat(refused.<Integer>json("$.issued")).isZero();
		assertThat(refused.<List<Boolean>>json("$.skipped[*].needsConfirmation")).containsExactly(false, true);
		Response confirmed = ownerA.post(url, "{\"invoices\":[" + batchItem(warned, 0) + "],\"acceptWarnings\":true}");
		assertThat(confirmed.<Integer>json("$.issued")).isEqualTo(1);
		assertThat(ownerA.get(invoices() + "?status=ISSUED").<List<String>>json("$.items[*].invoiceNumber"))
				.containsExactlyInAnyOrder(String.format("HD-%d-000001", YEAR), String.format("HD-%d-000002", YEAR));
		assertThat(((Number) TestPostgres.scalar("SELECT last_number FROM \"" + a.schema() + "\".invoice_number_counters WHERE year = " + YEAR)).intValue()).isEqualTo(2);

		assertThat(ownerA.post(url, "{\"invoices\":[]}").status()).isEqualTo(400);
		assertThat(ownerA.post(url, "{\"invoices\":[{\"id\":\"" + UUID.randomUUID() + "\",\"version\":0}]}").status()).isEqualTo(404);
	}

	@Test
	@DisplayName("Đợt thu và báo phí: lọc theo kỳ và lớp, ghi lần đã gửi gần nhất; chỉ hóa đơn đã phát hành; đúng quyền và đúng tổ chức; lịch sử chỉ thêm")
	void shouldListCollectionAndRecordNotices() throws Exception {
		Fixture f = fixture();
		Response an = ownerA.post(drafts(), draft(f.an));
		ownerA.post(drafts(), draft(f.binh));
		String id = an.json("$.id");
		String collection = invoices() + "/collection?period=" + PERIOD;
		String notices = invoices() + "/" + id + "/notices";

		assertThat(ownerA.post(notices, "{}").status()).isEqualTo(409);
		ownerA.post(invoices() + "/" + id + "/issue", issueBody(an));
		Response listed = ownerA.get(collection + "&classId=" + f.classId);
		assertThat(listed.<Boolean>json("$.periodEnded")).isTrue();
		assertThat(listed.<List<String>>json("$.items[*].studentName")).containsExactly("An", "Bình");
		assertThat(listed.<List<String>>json("$.items[*].status")).containsExactly("ISSUED", "DRAFT");
		assertThat(listed.<List<String>>json("$.items[*].outstandingTotal")).containsExactly("300000", "0");
		assertThat((Object) listed.json("$.items[0].lastNotifiedAt")).isNull();
		assertThat(ownerA.get(collection + "&classId=" + UUID.randomUUID()).<List<Object>>json("$.items")).isEmpty();

		assertThat(ownerA.post(notices, "{}").status()).isEqualTo(201);
		assertThat(ownerA.post(notices, "{}").status()).isEqualTo(201);
		assertThat((Object) ownerA.get(collection).json("$.items[0].lastNotifiedAt")).isNotNull();
		assertTenantRoleRejected("DELETE FROM invoice_notices");
		assertTenantRoleRejected("UPDATE invoice_notices SET noted_at = now()");

		grant(a, "ql@example.com", TenantRole.MANAGER);
		grant(a, "gv@example.com", TenantRole.TEACHER);
		TestHttpClient manager = loggedIn("ql@example.com");
		TestHttpClient teacher = loggedIn("gv@example.com");
		assertThat(manager.get(collection).status()).isEqualTo(200);
		assertThat(manager.post(invoices() + "/issue-batch", "{\"invoices\":[" + batchItem(an, 0) + "]}").status()).isEqualTo(403);
		assertThat(teacher.get(collection).status()).isEqualTo(403);
		assertThat(teacher.post(notices, "{}").status()).isEqualTo(403);

		TestHttpClient ownerB = loggedIn("chu.b@example.com");
		String ofB = "/api/v1/tenants/" + b.id() + "/invoices";
		assertThat(ownerB.get(ofB + "/collection?period=" + PERIOD).<List<Object>>json("$.items")).isEmpty();
		assertThat(ownerB.post(ofB + "/" + id + "/notices", "{}").status()).isEqualTo(404);
		assertThat(ownerB.post(ofB + "/issue-batch", "{\"invoices\":[" + batchItem(an, 0) + "]}").status()).isEqualTo(404);
	}

	// ---------- Hỗ trợ ----------

	private static String batchItem(Response draft, int versionOffset) {
		return "{\"id\":\"" + draft.json("$.id") + "\",\"version\":" + (draft.<Integer>json("$.version") + versionOffset) + "}";
	}

	/** Lớp Toán ACTIVE, chính sách 150k/buổi, ba buổi ngày 5/12/19 của kỳ trước đã chốt. An: có mặt, đi muộn, vắng có phép (300k); Bình: có mặt, vắng có phép, vắng không phép (300k). */
	private final class Fixture {

		final String classId;
		final String an;
		final String binh;
		final String anEnrollment;
		final String binhEnrollment;
		final List<String> sessions = new ArrayList<>();

		Fixture() throws Exception {
			classId = activeClass("Toán");
			String policyId = ownerA.post(base(a) + "/fee-policies", "{\"name\":\"Theo buổi 150k\",\"type\":\"PER_SESSION\",\"amount\":\"150000\"}").json("$.id");
			an = student("An");
			binh = student("Bình");
			anEnrollment = enroll(classId, an, PERIOD.atDay(1));
			binhEnrollment = enroll(classId, binh, PERIOD.atDay(1));
			for (String enrollment : List.of(anEnrollment, binhEnrollment)) {
				assertThat(ownerA.post(classes() + "/" + classId + "/enrollments/" + enrollment + "/fee-policies",
						"{\"feePolicyId\":\"" + policyId + "\",\"effectiveFrom\":\"" + PERIOD.atDay(1) + "\"}").status()).isEqualTo(201);
			}
			String[][] marks = { { "PRESENT", "PRESENT" }, { "LATE", "ABSENT_EXCUSED" }, { "ABSENT_EXCUSED", "ABSENT_UNEXCUSED" } };
			int[] days = { 5, 12, 19 };
			for (int i = 0; i < days.length; i++) {
				String sessionId = ownerA.post(InvoiceIssuingApiIT.this.sessions(classId), session(PERIOD.atDay(days[i]))).json("$.id");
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
		return "{\"studentId\":\"" + studentId + "\",\"period\":\"" + PERIOD + "\"}";
	}

	private static String issueBody(Response draft) {
		return "{\"version\":" + draft.<Integer>json("$.version") + "}";
	}

	private static String session(LocalDate date) {
		return "{\"date\":\"" + date + "\",\"startTime\":\"18:00\",\"endTime\":\"19:00\"}";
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

	private static List<Integer> statuses(ExecutorService pool, List<Callable<Integer>> calls) throws Exception {
		List<Integer> results = new ArrayList<>();
		for (Future<Integer> future : pool.invokeAll(calls)) {
			results.add(future.get());
		}
		return results;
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

	/** new_value của audit mới nhất theo hành động. */
	private String auditNewValue(String action) throws SQLException {
		try (Connection connection = TestPostgres.connect(TestPostgres.TENANT_USER, TestPostgres.TENANT_PW);
				java.sql.PreparedStatement statement = connection
						.prepareStatement("SELECT new_value FROM \"" + a.schema() + "\".audit_events WHERE action = ? ORDER BY occurred_at, id LIMIT 1")) {
			statement.setString(1, action);
			try (java.sql.ResultSet resultSet = statement.executeQuery()) {
				assertThat(resultSet.next()).isTrue();
				return resultSet.getString(1);
			}
		}
	}

	private void assertSqlRejected(String sql) {
		assertThatThrownBy(() -> TestPostgres.execute(sql)).as(sql).isInstanceOf(SQLException.class);
	}

	/** Chạy bằng chính role runtime của tenant (không phải role migration/superuser) để kiểm tra quyền bị thu. */
	private void assertTenantRoleRejected(String sql) {
		assertThatThrownBy(() -> {
			try (Connection connection = TestPostgres.connect(TestPostgres.TENANT_USER, TestPostgres.TENANT_PW); java.sql.Statement statement = connection.createStatement()) {
				statement.execute("SET search_path TO \"" + a.schema() + "\"");
				statement.execute(sql);
			}
		}).as(sql).isInstanceOf(SQLException.class);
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

	private String invoices() {
		return base(a) + "/invoices";
	}

	private String drafts() {
		return invoices() + "/drafts";
	}

}
