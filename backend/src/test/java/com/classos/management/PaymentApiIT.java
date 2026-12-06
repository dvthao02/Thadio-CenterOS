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

/** TASK-022 (FIN-003, BR-009): ghi nhận thu một phần/đủ, phân bổ, chống ghi trùng và thu vượt, hủy phiếu, tương tác với điều chỉnh/hủy hóa đơn. */
class PaymentApiIT extends AbstractTenantIT {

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
	@DisplayName("FIN-003: thu một phần rồi thu đủ — tự phân bổ hóa đơn cũ nhất trước; số đã thu/còn lại và trạng thái UNPAID/PARTIAL/PAID suy ra đúng")
	void shouldRecordPartialThenFullPayment() throws Exception {
		Fixture f = fixture();
		assertThat(paymentStatus(f.anOld)).isEqualTo("UNPAID");
		Response partial = pay(ownerA, body(f.an, "400000", "CASH", null), "key-partial-1");
		assertThat(partial.status()).isEqualTo(201);
		assertThat(partial.<Object>json("$.amount")).isEqualTo("400000");
		assertThat(partial.<String>json("$.status")).isEqualTo("RECORDED");
		assertThat(partial.<String>json("$.method")).isEqualTo("CASH");
		assertThat(partial.<String>json("$.receivedOn")).isEqualTo(TODAY.toString());
		assertThat(partial.<String>json("$.studentName")).isEqualTo("An");
		assertThat(partial.<List<Object>>json("$.allocations[*].amount")).containsExactly("300000", "100000");
		assertThat(partial.<List<String>>json("$.allocations[*].period")).containsExactly(OLD.toString(), PERIOD.toString());

		assertThat(paymentStatus(f.anOld)).isEqualTo("PAID");
		Response mid = ownerA.get(invoices() + "/" + f.anPeriod);
		assertThat(mid.<String>json("$.paymentStatus")).isEqualTo("PARTIAL");
		assertThat(mid.<Object>json("$.paidTotal")).isEqualTo("100000");
		assertThat(mid.<Object>json("$.outstandingTotal")).isEqualTo("200000");
		assertThat(mid.<Object>json("$.payableTotal")).isEqualTo("300000");

		Response rest = pay(ownerA, body(f.an, "200000", "BANK_TRANSFER", TODAY.minusDays(1)), "key-partial-2");
		assertThat(rest.status()).isEqualTo(201);
		assertThat(rest.<String>json("$.receivedOn")).isEqualTo(TODAY.minusDays(1).toString());
		assertThat(rest.<List<Object>>json("$.allocations[*].amount")).containsExactly("200000");
		Response done = ownerA.get(invoices() + "/" + f.anPeriod);
		assertThat(done.<String>json("$.paymentStatus")).isEqualTo("PAID");
		assertThat(done.<Object>json("$.outstandingTotal")).isEqualTo("0");

		Response extra = pay(ownerA, body(f.an, "1", "CASH", null), "key-partial-3");
		assertThat(extra.status()).isEqualTo(409);
		assertThat(extra.<String>json("$.code")).isEqualTo("PAYMENT_EXCEEDS_OUTSTANDING");
		assertThat(paymentStatus(f.binhInvoice)).isEqualTo("UNPAID");
		assertThat(rowCount("payments")).isEqualTo(2);
		assertThat(auditActions().stream().filter("payment.recorded"::equals).count()).isEqualTo(2);
	}

	@Test
	@DisplayName("Thu vượt tổng còn phải thu bị từ chối và không ghi gì; học viên chưa có hóa đơn phát hành cũng không thu được")
	void shouldRejectOverpayment() throws Exception {
		Fixture f = fixture();
		Response over = pay(ownerA, body(f.an, "600001", "CASH", null), "key-over-1");
		assertThat(over.status()).isEqualTo(409);
		assertThat(over.<String>json("$.code")).isEqualTo("PAYMENT_EXCEEDS_OUTSTANDING");
		assertThat(over.<String>json("$.detail")).contains("600000");
		assertThat(rowCount("payments")).isZero();
		assertThat(rowCount("payment_allocations")).isZero();
		assertThat(pay(ownerA, body(f.an, "600000", "CASH", null), "key-exact-1").status()).isEqualTo(201);

		String nobody = student("Chi");
		assertThat(pay(ownerA, body(nobody, "1000", "CASH", null), "key-nobody-1").<String>json("$.code")).isEqualTo("PAYMENT_EXCEEDS_OUTSTANDING");
	}

	@Test
	@DisplayName("Phân bổ chỉ định: tổng phải bằng số tiền, không vượt phần còn lại của từng hóa đơn, chỉ hóa đơn đã phát hành của chính học viên")
	void shouldAllocateExplicitly() throws Exception {
		Fixture f = fixture();
		assertThat(pay(ownerA, withAllocations(f.an, "150000", f.anPeriod, "100000"), "key-ex-1").status()).isEqualTo(400);
		assertThat(pay(ownerA, withAllocations(f.an, "400000", f.anPeriod, "400000"), "key-ex-2").<String>json("$.code")).isEqualTo("PAYMENT_EXCEEDS_OUTSTANDING");
		assertThat(pay(ownerA, withAllocations(f.an, "1000", f.binhInvoice, "1000"), "key-ex-3").status()).isEqualTo(404);
		assertThat(pay(ownerA, withAllocations(f.an, "1000", UUID.randomUUID().toString(), "1000"), "key-ex-4").status()).isEqualTo(404);
		assertThat(pay(ownerA, withAllocations(f.an, "2000", f.anPeriod, "1000", f.anPeriod, "1000"), "key-ex-5").status()).isEqualTo(400);
		assertThat(pay(ownerA, withAllocations(f.an, "1000", f.anPeriod, "0"), "key-ex-6").status()).isEqualTo(400);
		assertThat(rowCount("payments")).isZero();

		Response ok = pay(ownerA, withAllocations(f.an, "250000", f.anPeriod, "100000", f.anOld, "150000"), "key-ex-7");
		assertThat(ok.status()).isEqualTo(201);
		assertThat(ok.<List<Object>>json("$.allocations[*].amount")).containsExactly("150000", "100000");
		assertThat(ownerA.get(invoices() + "/" + f.anOld).<Object>json("$.outstandingTotal")).isEqualTo("150000");
		assertThat(ownerA.get(invoices() + "/" + f.anPeriod).<Object>json("$.outstandingTotal")).isEqualTo("200000");
	}

	@Test
	@DisplayName("Idempotency-Key: bắt buộc; gửi lại cùng khóa trả bản ghi cũ (200) không ghi thêm; khóa dùng cho khoản thu khác bị 409")
	void shouldBeIdempotent() throws Exception {
		Fixture f = fixture();
		assertThat(ownerA.post(payments(), body(f.an, "1000", "CASH", null)).status()).isEqualTo(400);
		assertThat(pay(ownerA, body(f.an, "1000", "CASH", null), "short").status()).isEqualTo(400);
		assertThat(pay(ownerA, body(f.an, "1000", "CASH", null), "khoa-co-@-ky-tu").status()).isEqualTo(400);

		Response first = pay(ownerA, body(f.an, "100000", "CASH", null), "retry-key-1");
		Response again = pay(ownerA, body(f.an, "100000", "CASH", null), "retry-key-1");
		assertThat(first.status()).isEqualTo(201);
		assertThat(again.status()).isEqualTo(200);
		assertThat(again.<String>json("$.id")).isEqualTo(first.<String>json("$.id"));
		assertThat(rowCount("payments")).isEqualTo(1);
		assertThat(rowCount("payment_allocations")).isEqualTo(1);
		assertThat(ownerA.get(invoices() + "/" + f.anOld).<Object>json("$.paidTotal")).isEqualTo("100000");

		Response different = pay(ownerA, body(f.an, "200000", "CASH", null), "retry-key-1");
		assertThat(different.status()).isEqualTo(409);
		assertThat(different.<String>json("$.code")).isEqualTo("IDEMPOTENCY_KEY_REUSED");
		assertThat(pay(ownerA, body(f.binh, "100000", "CASH", null), "retry-key-1").<String>json("$.code")).isEqualTo("IDEMPOTENCY_KEY_REUSED");
		assertThat(rowCount("payments")).isEqualTo(1);
	}

	@Test
	@DisplayName("Đồng thời: cùng Idempotency-Key chỉ ghi một lần; hai khoản thu khác khóa cùng vượt số còn lại thì chỉ một thành công và tổng thu không vượt số phải thu")
	void shouldHandleConcurrentPayments() throws Exception {
		Fixture f = fixture();
		TestHttpClient client1 = loggedIn("chu.a@example.com");
		TestHttpClient client2 = loggedIn("chu.a@example.com");
		ExecutorService pool = Executors.newFixedThreadPool(2);
		try {
			List<Callable<Integer>> sameKey = List.of(() -> pay(client1, body(f.an, "100000", "CASH", null), "same-key-1").status(),
					() -> pay(client2, body(f.an, "100000", "CASH", null), "same-key-1").status());
			assertThat(statuses(pool, sameKey)).containsExactlyInAnyOrder(201, 200);
			assertThat(rowCount("payments")).isEqualTo(1);

			// Còn 500000: hai khoản 300000 khác khóa cùng lúc → chỉ một thành công.
			List<Callable<Integer>> race = List.of(() -> pay(client1, body(f.an, "300000", "CASH", null), "race-key-1").status(),
					() -> pay(client2, body(f.an, "300000", "CASH", null), "race-key-2").status());
			assertThat(statuses(pool, race)).containsExactlyInAnyOrder(201, 409);
			assertThat(((Number) TestPostgres.scalar("SELECT sum(amount) FROM \"" + a.schema() + "\".payment_allocations")).intValue()).isEqualTo(400000);
			assertThat(rowCount("payments")).isEqualTo(2);
		}
		finally {
			pool.shutdownNow();
		}
	}

	@Test
	@DisplayName("Hủy phiếu thu: bắt buộc lý do, trả lại số còn phải thu, giữ lịch sử và audit, không hủy lại, thu lại được")
	void shouldVoidPayment() throws Exception {
		Fixture f = fixture();
		Response paid = pay(ownerA, body(f.an, "300000", "CASH", null), "void-key-1");
		String id = paid.json("$.id");
		String url = payments() + "/" + id + "/void";
		assertThat(ownerA.post(url, "{}").status()).isEqualTo(400);
		assertThat(ownerA.post(url, "{\"reason\":\"  \"}").status()).isEqualTo(400);
		assertThat(ownerA.post(payments() + "/" + UUID.randomUUID() + "/void", "{\"reason\":\"x\"}").status()).isEqualTo(404);

		Response voided = ownerA.post(url, "{\"reason\":\"Ghi nhầm học viên\"}");
		assertThat(voided.status()).isEqualTo(200);
		assertThat(voided.<String>json("$.status")).isEqualTo("VOID");
		assertThat(voided.<String>json("$.voidReason")).isEqualTo("Ghi nhầm học viên");
		assertThat(voided.<List<Object>>json("$.allocations")).hasSize(1);
		assertThat(ownerA.post(url, "{\"reason\":\"Lần hai\"}").status()).isEqualTo(409);
		assertThat(paymentStatus(f.anOld)).isEqualTo("UNPAID");
		assertThat(ownerA.get(invoices() + "/" + f.anOld).<Object>json("$.outstandingTotal")).isEqualTo("300000");
		assertThat(auditActions()).contains("payment.voided");
		// Gửi lại đúng khóa cũ vẫn trả phiếu đã hủy, không tự thu lại.
		Response replay = pay(ownerA, body(f.an, "300000", "CASH", null), "void-key-1");
		assertThat(replay.status()).isEqualTo(200);
		assertThat(replay.<String>json("$.status")).isEqualTo("VOID");
		assertThat(pay(ownerA, body(f.an, "300000", "CASH", null), "void-key-2").status()).isEqualTo(201);
		assertThat(paymentStatus(f.anOld)).isEqualTo("PAID");
	}

	@Test
	@DisplayName("Tương tác với hóa đơn: có tiền thu thì không hủy được hóa đơn; điều chỉnh không kéo số phải thu xuống dưới số đã thu; điều chỉnh tăng/giảm đổi số còn nợ")
	void shouldConstrainInvoiceChangesByPayments() throws Exception {
		Fixture f = fixture();
		String paymentId = pay(ownerA, body(f.an, "100000", "CASH", null), "int-key-1").json("$.id");
		assertThat(ownerA.post(invoices() + "/" + f.anOld + "/void", "{\"reason\":\"Hủy\"}").status()).isEqualTo(409);
		assertThat(ownerA.post(invoices() + "/" + f.anOld + "/adjustments", "{\"amount\":\"-250000\",\"reason\":\"Quá tay\"}").status()).isEqualTo(409);
		Response down = ownerA.post(invoices() + "/" + f.anOld + "/adjustments", "{\"amount\":\"-200000\",\"reason\":\"Giảm học phí\"}");
		assertThat(down.status()).isEqualTo(201);
		assertThat(down.<Object>json("$.payableTotal")).isEqualTo("100000");
		assertThat(down.<Object>json("$.outstandingTotal")).isEqualTo("0");
		assertThat(down.<String>json("$.paymentStatus")).isEqualTo("PAID");
		assertThat(ownerA.post(invoices() + "/" + f.anOld + "/adjustments", "{\"amount\":\"-1\",\"reason\":\"Thêm\"}").status()).isEqualTo(409);
		Response up = ownerA.post(invoices() + "/" + f.anOld + "/adjustments", "{\"amount\":\"50000\",\"reason\":\"Phụ thu\"}");
		assertThat(up.<Object>json("$.outstandingTotal")).isEqualTo("50000");
		assertThat(up.<String>json("$.paymentStatus")).isEqualTo("PARTIAL");

		assertThat(ownerA.post(payments() + "/" + paymentId + "/void", "{\"reason\":\"Hoàn tác\"}").status()).isEqualTo(200);
		assertThat(ownerA.post(invoices() + "/" + f.anOld + "/void", "{\"reason\":\"Hủy sau khi hoàn tác\"}").status()).isEqualTo(200);
		// Hóa đơn đã hủy không nhận tiền nữa.
		assertThat(pay(ownerA, withAllocations(f.an, "1000", f.anOld, "1000"), "int-key-2").status()).isEqualTo(409);
	}

	@Test
	@DisplayName("Danh sách: lọc theo học viên/trạng thái/khoảng ngày thu, phân trang; hóa đơn lọc theo paymentStatus")
	void shouldListAndFilter() throws Exception {
		Fixture f = fixture();
		String first = pay(ownerA, body(f.an, "100000", "CASH", TODAY.minusDays(10)), "list-key-1").json("$.id");
		pay(ownerA, body(f.binh, "300000", "BANK_TRANSFER", TODAY.minusDays(2)), "list-key-2");
		pay(ownerA, body(f.an, "50000", "CASH", null), "list-key-3");
		ownerA.post(payments() + "/" + first + "/void", "{\"reason\":\"Nhầm\"}");

		assertThat(ownerA.get(payments()).<Integer>json("$.totalItems")).isEqualTo(3);
		assertThat(ownerA.get(payments() + "?studentId=" + f.an).<Integer>json("$.totalItems")).isEqualTo(2);
		assertThat(ownerA.get(payments() + "?status=VOID").<Integer>json("$.totalItems")).isEqualTo(1);
		assertThat(ownerA.get(payments() + "?status=RECORDED").<List<Object>>json("$.items[*].amount")).containsExactly("50000", "300000");
		assertThat(ownerA.get(payments() + "?from=" + TODAY.minusDays(3) + "&to=" + TODAY).<Integer>json("$.totalItems")).isEqualTo(2);
		assertThat(ownerA.get(payments() + "?size=1&page=2").<List<Object>>json("$.items")).hasSize(1);
		assertThat(ownerA.get(payments() + "?from=" + TODAY + "&to=" + TODAY.minusDays(1)).status()).isEqualTo(400);
		assertThat(ownerA.get(payments() + "?status=KHAC").status()).isEqualTo(400);
		assertThat(ownerA.get(payments() + "?size=101").status()).isEqualTo(400);

		// Còn lại: HD của An kỳ cũ đã thu 50000 (phiếu 100000 đã hủy), Bình đã thu đủ.
		assertThat(ownerA.get(invoices() + "?paymentStatus=PAID").<Integer>json("$.totalItems")).isEqualTo(1);
		assertThat(ownerA.get(invoices() + "?paymentStatus=PARTIAL").<Integer>json("$.totalItems")).isEqualTo(1);
		assertThat(ownerA.get(invoices() + "?paymentStatus=UNPAID").<Integer>json("$.totalItems")).isEqualTo(1);
		assertThat(ownerA.get(invoices() + "?paymentStatus=PARTIAL").<List<String>>json("$.items[*].studentName")).containsExactly("An");
		assertThat(ownerA.get(invoices() + "?paymentStatus=KHAC").status()).isEqualTo(400);
	}

	@Test
	@DisplayName("Kiểm tra đầu vào: số tiền sai, ngày tương lai, học viên không tồn tại, hình thức lạ, ghi chú quá dài")
	void shouldValidateRequest() throws Exception {
		Fixture f = fixture();
		int n = 0;
		for (String amount : List.of("0", "-5", "100.5", "1e5", "abc", "", "1000000001")) {
			assertThat(pay(ownerA, body(f.an, amount, "CASH", null), "val-key-" + n++).status()).as(amount).isEqualTo(400);
		}
		assertThat(pay(ownerA, body(f.an, "1000", "CASH", TODAY.plusDays(1)), "val-future").status()).isEqualTo(400);
		assertThat(pay(ownerA, body(UUID.randomUUID().toString(), "1000", "CASH", null), "val-unknown").status()).isEqualTo(404);
		assertThat(pay(ownerA, "{\"studentId\":\"" + f.an + "\",\"amount\":\"1000\",\"method\":\"THE\"}", "val-method").status()).isEqualTo(400);
		assertThat(pay(ownerA, "{\"studentId\":\"" + f.an + "\",\"amount\":\"1000\"}", "val-nomethod").status()).isEqualTo(400);
		assertThat(pay(ownerA, "{\"amount\":\"1000\",\"method\":\"CASH\"}", "val-nostudent").status()).isEqualTo(400);
		assertThat(pay(ownerA, "{\"studentId\":\"" + f.an + "\",\"amount\":\"1000\",\"method\":\"CASH\",\"note\":\"" + "n".repeat(501) + "\"}", "val-note").status())
				.isEqualTo(400);
		assertThat(rowCount("payments")).isZero();
	}

	@Test
	@DisplayName("Quyền: chủ/kế toán ghi và hủy thu; quản lý chỉ xem; giáo viên không có quyền tài chính; chưa đăng nhập 401")
	void shouldEnforceRoles() throws Exception {
		Fixture f = fixture();
		String id = pay(ownerA, body(f.an, "100000", "CASH", null), "role-key-0").json("$.id");
		grant(a, "kt@example.com", TenantRole.ACCOUNTANT);
		grant(a, "ql@example.com", TenantRole.MANAGER);
		grant(a, "gv@example.com", TenantRole.TEACHER);
		TestHttpClient accountant = loggedIn("kt@example.com");
		TestHttpClient manager = loggedIn("ql@example.com");
		TestHttpClient teacher = loggedIn("gv@example.com");

		assertThat(pay(accountant, body(f.an, "50000", "CASH", null), "role-key-1").status()).isEqualTo(201);
		assertThat(accountant.get(payments() + "/" + id).status()).isEqualTo(200);
		assertThat(manager.get(payments()).status()).isEqualTo(200);
		assertThat(manager.get(payments() + "/" + id).status()).isEqualTo(200);
		assertThat(pay(manager, body(f.an, "50000", "CASH", null), "role-key-2").status()).isEqualTo(403);
		assertThat(manager.post(payments() + "/" + id + "/void", "{\"reason\":\"x\"}").status()).isEqualTo(403);
		assertThat(teacher.get(payments()).status()).isEqualTo(403);
		assertThat(pay(teacher, body(f.an, "50000", "CASH", null), "role-key-3").status()).isEqualTo(403);
		assertThat(accountant.post(payments() + "/" + id + "/void", "{\"reason\":\"Kế toán hủy\"}").status()).isEqualTo(200);
		assertThat(new TestHttpClient(port).get(payments()).status()).isEqualTo(401);
	}

	@Test
	@DisplayName("Cách ly tenant: không xem/hủy phiếu thu hay ghi thu cho học viên và hóa đơn của tổ chức khác dù biết id")
	void shouldIsolateTenants() throws Exception {
		Fixture f = fixture();
		String id = pay(ownerA, body(f.an, "100000", "CASH", null), "iso-key-1").json("$.id");
		TestHttpClient ownerB = loggedIn("chu.b@example.com");
		String bPayments = "/api/v1/tenants/" + b.id() + "/payments";
		assertThat(ownerB.get(bPayments + "/" + id).status()).isEqualTo(404);
		assertThat(ownerB.post(bPayments + "/" + id + "/void", "{\"reason\":\"x\"}").status()).isEqualTo(404);
		assertThat(ownerB.postWithHeader(bPayments, body(f.an, "1000", "CASH", null), "Idempotency-Key", "iso-key-2").status()).isEqualTo(404);
		assertThat(ownerB.get(bPayments).<Integer>json("$.totalItems")).isZero();
		assertThat(ownerA.get(payments() + "/" + id).<String>json("$.status")).isEqualTo("RECORDED");
	}

	@Test
	@DisplayName("DB tự bảo vệ: phiếu bất biến, không xóa, phân bổ phải đủ và đúng học viên/hóa đơn đã phát hành/không vượt phải thu; không hủy hóa đơn đã thu qua SQL")
	void shouldEnforceConstraintsInDatabase() throws Exception {
		Fixture f = fixture();
		String id = pay(ownerA, body(f.an, "100000", "CASH", null), "db-key-0000").json("$.id");
		String schema = "\"" + a.schema() + "\"";
		String insertPayment = "INSERT INTO " + schema + ".payments (id, student_id, amount, method, received_on, idempotency_key, recorded_by) VALUES ('%s', '" + f.an
				+ "', %s, '%s', '" + TODAY + "', '%s', '" + UUID.randomUUID() + "')";

		assertSqlRejected("UPDATE " + schema + ".payments SET amount = 1 WHERE id = '" + id + "'");
		assertSqlRejected("UPDATE " + schema + ".payments SET student_id = '" + f.binh + "' WHERE id = '" + id + "'");
		assertSqlRejected("UPDATE " + schema + ".payments SET note = 'sửa' WHERE id = '" + id + "'");
		assertSqlRejected("UPDATE " + schema + ".payments SET status = 'VOID' WHERE id = '" + id + "'");
		assertTenantRoleRejected("DELETE FROM payments WHERE id = '" + id + "'");
		assertTenantRoleRejected("UPDATE payment_allocations SET amount = 1 WHERE payment_id = '" + id + "'");
		assertTenantRoleRejected("DELETE FROM payment_allocations WHERE payment_id = '" + id + "'");
		// Phiếu không có phân bổ đủ bị chặn khi commit.
		assertSqlRejected(String.format(insertPayment, UUID.randomUUID(), "5000", "CASH", "db-orphan-1"));
		assertSqlRejected(String.format(insertPayment, UUID.randomUUID(), "0", "CASH", "db-zero-001"));
		assertSqlRejected(String.format(insertPayment, UUID.randomUUID(), "5000", "THE", "db-method-1"));
		assertSqlRejected(String.format(insertPayment, UUID.randomUUID(), "5000", "CASH", "ngan"));
		assertSqlRejected(String.format(insertPayment, UUID.randomUUID(), "5000", "CASH", "db-key-0000"));

		// Phân bổ trực tiếp: vượt phải thu, sai học viên, số 0.
		assertSqlRejected("INSERT INTO " + schema + ".payment_allocations (payment_id, invoice_id, amount) VALUES ('" + id + "', '" + f.anOld + "', 999999)");
		assertSqlRejected("INSERT INTO " + schema + ".payment_allocations (payment_id, invoice_id, amount) VALUES ('" + id + "', '" + f.binhInvoice + "', 1000)");
		assertSqlRejected("INSERT INTO " + schema + ".payment_allocations (payment_id, invoice_id, amount) VALUES ('" + id + "', '" + f.anOld + "', 0)");
		// Hóa đơn đã thu tiền không hủy được qua SQL; điều chỉnh không kéo dưới số đã thu.
		assertSqlRejected("UPDATE " + schema + ".invoices SET status = 'VOID', voided_at = now(), void_reason = 'sql' WHERE id = '" + f.anOld + "'");
		assertSqlRejected("INSERT INTO " + schema + ".invoice_adjustments (invoice_id, amount, reason, created_by) VALUES ('" + f.anOld + "', -250000, 'sql', '" + UUID.randomUUID() + "')");
		// Phiếu đã hủy không nhận phân bổ mới và không sống lại.
		assertThat(ownerA.post(payments() + "/" + id + "/void", "{\"reason\":\"Hủy\"}").status()).isEqualTo(200);
		assertSqlRejected("INSERT INTO " + schema + ".payment_allocations (payment_id, invoice_id, amount) VALUES ('" + id + "', '" + f.anOld + "', 1000)");
		assertSqlRejected("UPDATE " + schema + ".payments SET status = 'RECORDED', voided_at = NULL, voided_by = NULL, void_reason = NULL WHERE id = '" + id + "'");
		assertThat(rowCount("payments")).isEqualTo(1);
	}

	// ---------- Hỗ trợ ----------

	/**
	 * An: lớp Toán từ đầu tháng trước nữa; hai buổi tháng trước nữa (300k) và hai buổi tháng trước (300k). Bình: hai buổi tháng trước (300k).
	 * Cả ba hóa đơn đã phát hành theo thứ tự An (kỳ cũ), An (kỳ gần), Bình.
	 */
	private final class Fixture {

		final String an;
		final String binh;
		final String anOld;
		final String anPeriod;
		final String binhInvoice;

		Fixture() throws Exception {
			String classId = activeClass("Toán");
			String policyId = ownerA.post(base(a) + "/fee-policies", "{\"name\":\"Theo buổi 150k\",\"type\":\"PER_SESSION\",\"amount\":\"150000\"}").json("$.id");
			an = student("An");
			binh = student("Bình");
			String anEnrollment = enroll(classId, an, OLD.atDay(1));
			String binhEnrollment = enroll(classId, binh, PERIOD.atDay(1));
			assign(classId, anEnrollment, policyId, OLD.atDay(1));
			assign(classId, binhEnrollment, policyId, PERIOD.atDay(1));
			closedSession(classId, OLD.atDay(10), mark(anEnrollment, "PRESENT"));
			closedSession(classId, OLD.atDay(20), mark(anEnrollment, "PRESENT"));
			closedSession(classId, PERIOD.atDay(5), mark(anEnrollment, "PRESENT"), mark(binhEnrollment, "PRESENT"));
			closedSession(classId, PERIOD.atDay(12), mark(anEnrollment, "LATE"), mark(binhEnrollment, "PRESENT"));
			anOld = issue(an, OLD);
			anPeriod = issue(an, PERIOD);
			binhInvoice = issue(binh, PERIOD);
		}

	}

	private Fixture fixture() throws Exception {
		return new Fixture();
	}

	private Response pay(TestHttpClient client, String json, String key) throws Exception {
		return client.postWithHeader(payments(), json, "Idempotency-Key", key);
	}

	private String issue(String studentId, YearMonth period) throws Exception {
		Response draft = ownerA.post(drafts(), "{\"studentId\":\"" + studentId + "\",\"period\":\"" + period + "\"}");
		assertThat(draft.status()).isEqualTo(201);
		Response issued = ownerA.post(invoices() + "/" + draft.json("$.id") + "/issue", "{\"version\":" + draft.<Integer>json("$.version") + "}");
		assertThat(issued.status()).isEqualTo(200);
		return issued.json("$.id");
	}

	private void closedSession(String classId, LocalDate date, String... marks) throws Exception {
		String sessionId = ownerA.post(classes() + "/" + classId + "/sessions", "{\"date\":\"" + date + "\",\"startTime\":\"18:00\",\"endTime\":\"19:00\"}").json("$.id");
		String url = classes() + "/" + classId + "/sessions/" + sessionId;
		assertThat(ownerA.put(url + "/attendance", "{\"marks\":[" + String.join(",", marks) + "]}").status()).isEqualTo(200);
		assertThat(ownerA.post(url + "/complete", "{}").status()).isEqualTo(200);
	}

	private static String mark(String enrollmentId, String status) {
		return "{\"enrollmentId\":\"" + enrollmentId + "\",\"status\":\"" + status + "\"}";
	}

	private void assign(String classId, String enrollmentId, String policyId, LocalDate from) throws Exception {
		assertThat(ownerA.post(classes() + "/" + classId + "/enrollments/" + enrollmentId + "/fee-policies",
				"{\"feePolicyId\":\"" + policyId + "\",\"effectiveFrom\":\"" + from + "\"}").status()).isEqualTo(201);
	}

	private String paymentStatus(String invoiceId) throws Exception {
		return ownerA.get(invoices() + "/" + invoiceId).json("$.paymentStatus");
	}

	private static String body(String studentId, String amount, String method, LocalDate receivedOn) {
		return "{\"studentId\":\"" + studentId + "\",\"amount\":\"" + amount + "\",\"method\":\"" + method + "\""
				+ (receivedOn == null ? "" : ",\"receivedOn\":\"" + receivedOn + "\"") + "}";
	}

	/** Các cặp (invoiceId, amount) lặp lại. */
	private static String withAllocations(String studentId, String amount, String... pairs) {
		StringBuilder allocations = new StringBuilder();
		for (int i = 0; i < pairs.length; i += 2) {
			if (i > 0) {
				allocations.append(',');
			}
			allocations.append("{\"invoiceId\":\"").append(pairs[i]).append("\",\"amount\":\"").append(pairs[i + 1]).append("\"}");
		}
		return "{\"studentId\":\"" + studentId + "\",\"amount\":\"" + amount + "\",\"method\":\"CASH\",\"allocations\":[" + allocations + "]}";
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

	private int rowCount(String table) throws SQLException {
		return ((Number) TestPostgres.scalar("SELECT count(*) FROM \"" + a.schema() + "\"." + table)).intValue();
	}

	private void assertSqlRejected(String sql) {
		assertThatThrownBy(() -> TestPostgres.execute(sql)).as(sql).isInstanceOf(SQLException.class);
	}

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

	private String invoices() {
		return base(a) + "/invoices";
	}

	private String drafts() {
		return invoices() + "/drafts";
	}

	private String payments() {
		return base(a) + "/payments";
	}

}
