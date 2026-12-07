package com.classos.management;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.SQLException;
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

/** TASK-030: tài khoản nhận tiền của tổ chức và mã VietQR thu đúng số còn phải thu (phía quản lý và phía phụ huynh). */
class PaymentQrApiIT extends AbstractTenantIT {

	private static final String PASSWORD = "mat-khau-dung-123";
	private static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
	private static final YearMonth PERIOD = YearMonth.now(ZONE).minusMonths(1);
	private static final String BANK = "{\"bankBin\":\"970415\",\"bankName\":\"VietinBank\",\"accountNumber\":\"113366668888\",\"accountName\":\"NGUYEN VAN A\"}";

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
	@DisplayName("Tài khoản nhận tiền: chưa cấu hình thì 404; chỉ OWNER lưu; kế toán/quản lý xem được; dữ liệu sai bị từ chối; đổi tài khoản có audit che số")
	void shouldManageBankAccount() throws Exception {
		String url = base(a) + "/settings/bank-account";
		assertThat(ownerA.get(url).status()).isEqualTo(404);
		grant(a, "ql@example.com", TenantRole.MANAGER);
		grant(a, "kt@example.com", TenantRole.ACCOUNTANT);
		grant(a, "gv@example.com", TenantRole.TEACHER);
		assertThat(loggedIn("ql@example.com").put(url, BANK).status()).isEqualTo(403);
		assertThat(loggedIn("kt@example.com").put(url, BANK).status()).isEqualTo(403);
		assertThat(loggedIn("gv@example.com").get(url).status()).isEqualTo(403);

		assertThat(ownerA.put(url, BANK.replace("970415", "9704")).status()).isEqualTo(400);
		assertThat(ownerA.put(url, BANK.replace("113366668888", "1133 6666")).status()).isEqualTo(400);
		assertThat(ownerA.put(url, BANK.replace("NGUYEN VAN A", "")).status()).isEqualTo(400);
		assertThat(ownerA.put(url, "{}").status()).isEqualTo(400);

		Response saved = ownerA.put(url, BANK);
		assertThat(saved.status()).isEqualTo(200);
		assertThat(saved.<String>json("$.accountNumber")).isEqualTo("113366668888");
		assertThat(loggedIn("kt@example.com").get(url).<String>json("$.accountName")).isEqualTo("NGUYEN VAN A");
		assertThat(loggedIn("ql@example.com").get(url).status()).isEqualTo(200);

		assertThat(ownerA.put(url, BANK.replace("113366668888", "9999000011")).status()).isEqualTo(200);
		assertThat(ownerA.get(url).<String>json("$.accountNumber")).isEqualTo("9999000011");
		assertThat(rowCount("bank_account")).isEqualTo(1);
		assertThat(auditRows()).containsExactly("null->970415:********8888", "970415:********8888->970415:******0011");

		assertThat(new TestHttpClient(port).get(url).status()).isEqualTo(401);
		assertThat(loggedIn("chu.b@example.com").get(base(b) + "/settings/bank-account").status()).isEqualTo(404);
	}

	@Test
	@DisplayName("QR hóa đơn (quản lý): đúng số còn phải thu, nội dung là số hóa đơn, thu thêm thì số tiền giảm, thu đủ thì 409; chưa cấu hình/nháp → 409; SVG trả về")
	void shouldBuildInvoiceQrForOutstandingAmount() throws Exception {
		Fixture f = new Fixture();
		String qr = base(a) + "/invoices/" + f.invoice + "/payment-qr";
		assertThat(ownerA.get(qr).status()).isEqualTo(409);
		assertThat(ownerA.put(base(a) + "/settings/bank-account", BANK).status()).isEqualTo(200);

		Response response = ownerA.get(qr);
		assertThat(response.status()).isEqualTo(200);
		assertThat(response.<String>json("$.amount")).isEqualTo("300000");
		assertThat(response.<String>json("$.accountNumber")).isEqualTo("113366668888");
		String number = ownerA.get(base(a) + "/invoices/" + f.invoice).json("$.invoiceNumber");
		assertThat(response.<String>json("$.invoiceNumber")).isEqualTo(number);
		assertThat(response.<String>json("$.transferNote")).isEqualTo(number.replace("-", ""));
		String payload = response.json("$.payload");
		assertThat(payload).startsWith("000201010212").contains("A000000727").contains("0006970415").contains("5406300000").contains("0812" + number.replace("-", ""));

		Response svg = ownerA.get(qr + ".svg");
		assertThat(svg.status()).isEqualTo(200);
		assertThat(svg.body()).startsWith("<svg");

		assertThat(ownerA.postWithHeader(base(a) + "/payments", "{\"studentId\":\"" + f.an + "\",\"amount\":\"100000\",\"method\":\"CASH\"}", "Idempotency-Key", "qr-key-0001").status()).isEqualTo(201);
		assertThat(ownerA.get(qr).<String>json("$.amount")).isEqualTo("200000");
		assertThat(ownerA.get(qr).<String>json("$.payload")).contains("5406200000");
		assertThat(ownerA.postWithHeader(base(a) + "/payments", "{\"studentId\":\"" + f.an + "\",\"amount\":\"200000\",\"method\":\"BANK_TRANSFER\"}", "Idempotency-Key", "qr-key-0002").status()).isEqualTo(201);
		assertThat(ownerA.get(qr).status()).isEqualTo(409);

		// Hóa đơn nháp/không tồn tại.
		assertThat(ownerA.get(base(a) + "/invoices/" + UUID.randomUUID() + "/payment-qr").status()).isEqualTo(404);
	}

	@Test
	@DisplayName("Phân quyền và cách ly: giáo viên không lấy được QR; kế toán lấy được; tổ chức khác 404; phụ huynh không dùng được cổng quản lý")
	void shouldProtectInvoiceQr() throws Exception {
		Fixture f = new Fixture();
		ownerA.put(base(a) + "/settings/bank-account", BANK);
		String qr = base(a) + "/invoices/" + f.invoice + "/payment-qr";
		grant(a, "gv@example.com", TenantRole.TEACHER);
		grant(a, "kt@example.com", TenantRole.ACCOUNTANT);
		assertThat(loggedIn("gv@example.com").get(qr).status()).isEqualTo(403);
		assertThat(loggedIn("kt@example.com").get(qr).status()).isEqualTo(200);
		assertThat(loggedIn("me.an@example.com").get(qr).status()).isEqualTo(403);
		assertThat(new TestHttpClient(port).get(qr).status()).isEqualTo(401);
		TestHttpClient ownerB = loggedIn("chu.b@example.com");
		assertThat(ownerB.get(base(b) + "/invoices/" + f.invoice + "/payment-qr").status()).isEqualTo(404);
		assertThat(ownerB.get(base(a) + "/invoices/" + f.invoice + "/payment-qr").status()).isIn(403, 404);
	}

	@Test
	@DisplayName("QR cho phụ huynh: thấy mã của con mình với đúng số còn nợ; hóa đơn/con của người khác → 404; trung tâm chưa cấu hình → 409; đã đủ tiền → 409")
	void shouldLetParentPayChildInvoice() throws Exception {
		Fixture f = new Fixture();
		TestHttpClient mother = loggedIn("me.an@example.com");
		String path = learning() + "/children/" + f.an + "/invoices/" + f.invoice + "/payment-qr";
		assertThat(mother.get(path).status()).isEqualTo(409);
		ownerA.put(base(a) + "/settings/bank-account", BANK);

		Response response = mother.get(path);
		assertThat(response.status()).isEqualTo(200);
		assertThat(response.<String>json("$.amount")).isEqualTo("300000");
		assertThat(response.<String>json("$.accountName")).isEqualTo("NGUYEN VAN A");
		assertThat(response.<String>json("$.payload")).contains("5406300000");
		assertThat(mother.get(path + ".svg").body()).startsWith("<svg");
		assertThat(response.body()).doesNotContain("bankBin");

		// Bé khác (có phụ huynh khác) và hóa đơn của bé khác: không phân biệt với không tồn tại.
		String binh = ownerA.post(base(a) + "/students", "{\"fullName\":\"Bình\"}").json("$.id");
		assertThat(mother.get(learning() + "/children/" + binh + "/invoices/" + f.invoice + "/payment-qr").status()).isEqualTo(404);
		assertThat(mother.get(learning() + "/children/" + f.an + "/invoices/" + UUID.randomUUID() + "/payment-qr").status()).isEqualTo(404);
		assertThat(loggedIn("chu.a@example.com").get(path).status()).isEqualTo(403);
		assertThat(loggedIn("chu.b@example.com").get(path).status()).isIn(403, 404);

		assertThat(ownerA.postWithHeader(base(a) + "/payments", "{\"studentId\":\"" + f.an + "\",\"amount\":\"300000\",\"method\":\"CASH\"}", "Idempotency-Key", "qr-key-0003").status()).isEqualTo(201);
		assertThat(mother.get(path).status()).isEqualTo(409);
	}

	@Test
	@DisplayName("DB tự bảo vệ: chỉ một tài khoản, BIN và số tài khoản phải đúng dạng")
	void shouldEnforceBankAccountConstraints() throws Exception {
		new Fixture();
		ownerA.put(base(a) + "/settings/bank-account", BANK);
		String table = "\"" + a.schema() + "\".bank_account";
		String insert = "INSERT INTO " + table + " (bank_bin, account_number, account_name, updated_by) VALUES ('%s', '%s', 'X', '" + UUID.randomUUID() + "')";
		org.assertj.core.api.Assertions.assertThatThrownBy(() -> TestPostgres.execute(String.format(insert, "970436", "123456789"))).isInstanceOf(SQLException.class);
		org.assertj.core.api.Assertions.assertThatThrownBy(() -> TestPostgres.execute("UPDATE " + table + " SET bank_bin = '97'")).isInstanceOf(SQLException.class);
		org.assertj.core.api.Assertions.assertThatThrownBy(() -> TestPostgres.execute("UPDATE " + table + " SET account_number = '12 3'")).isInstanceOf(SQLException.class);
	}

	// ---------- Hỗ trợ ----------

	/** An: ghi danh từ đầu kỳ trước, hai buổi đã chốt (300.000đ), hóa đơn đã phát hành; mẹ có tài khoản me.an. */
	private final class Fixture {

		final String an;
		final String invoice;

		Fixture() throws Exception {
			String classId = ownerA.post(classes(), "{\"name\":\"Toán\"}").json("$.id");
			assertThat(ownerA.post(classes() + "/" + classId + "/status", "{\"target\":\"ACTIVE\"}").status()).isEqualTo(200);
			String policy = ownerA.post(base(a) + "/fee-policies", "{\"name\":\"Theo buổi 150k\",\"type\":\"PER_SESSION\",\"amount\":\"150000\"}").json("$.id");
			an = ownerA.post(base(a) + "/students", "{\"fullName\":\"An\"}").json("$.id");
			LocalDate from = PERIOD.atDay(1);
			String enrollment = ownerA.post(classes() + "/" + classId + "/enrollments", "{\"studentId\":\"" + an + "\",\"effectiveFrom\":\"" + from + "\"}").json("$.id");
			assertThat(ownerA.post(classes() + "/" + classId + "/enrollments/" + enrollment + "/fee-policies",
					"{\"feePolicyId\":\"" + policy + "\",\"effectiveFrom\":\"" + from + "\"}").status()).isEqualTo(201);
			for (int day : List.of(5, 12)) {
				String sessionId = ownerA.post(classes() + "/" + classId + "/sessions", "{\"date\":\"" + PERIOD.atDay(day) + "\",\"startTime\":\"18:00\",\"endTime\":\"19:00\"}").json("$.id");
				String url = classes() + "/" + classId + "/sessions/" + sessionId;
				assertThat(ownerA.put(url + "/attendance", "{\"marks\":[{\"enrollmentId\":\"" + enrollment + "\",\"status\":\"PRESENT\"}]}").status()).isEqualTo(200);
				assertThat(ownerA.post(url + "/complete", "{}").status()).isEqualTo(200);
			}
			String guardian = ownerA.post(base(a) + "/guardians", "{\"fullName\":\"Mẹ của An\"}").json("$.id");
			assertThat(ownerA.put(base(a) + "/students/" + an + "/guardians/" + guardian, "{\"relationship\":\"MOTHER\",\"isPrimary\":true}").status()).isEqualTo(200);
			assertThat(ownerA.post(base(a) + "/guardians/" + guardian + "/account", "{\"identifier\":\"me.an@example.com\",\"initialPassword\":\"" + PASSWORD + "\"}").status()).isEqualTo(201);
			Response draft = ownerA.post(base(a) + "/invoices/drafts", "{\"studentId\":\"" + an + "\",\"period\":\"" + PERIOD + "\"}");
			assertThat(draft.status()).isEqualTo(201);
			Response issued = ownerA.post(base(a) + "/invoices/" + draft.json("$.id") + "/issue", "{\"version\":" + draft.<Integer>json("$.version") + "}");
			assertThat(issued.status()).isEqualTo(200);
			invoice = issued.json("$.id");
		}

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

	private int rowCount(String table) throws SQLException {
		return ((Number) TestPostgres.scalar("SELECT count(*) FROM \"" + a.schema() + "\"." + table)).intValue();
	}

	private List<String> auditRows() throws SQLException {
		List<String> rows = new java.util.ArrayList<>();
		try (java.sql.Connection connection = TestPostgres.connect(TestPostgres.TENANT_USER, TestPostgres.TENANT_PW);
				java.sql.Statement statement = connection.createStatement();
				java.sql.ResultSet resultSet = statement.executeQuery("SELECT coalesce(old_value,'null') || '->' || coalesce(new_value,'null') FROM \"" + a.schema()
						+ "\".audit_events WHERE action = 'settings.bank_account_changed' ORDER BY occurred_at, id")) {
			while (resultSet.next()) {
				rows.add(resultSet.getString(1));
			}
		}
		return rows;
	}

	private String base(ProvisionedTenant tenant) {
		return "/api/v1/tenants/" + tenant.id();
	}

	private String classes() {
		return base(a) + "/classes";
	}

	private String learning() {
		return base(a) + "/learning";
	}

}
