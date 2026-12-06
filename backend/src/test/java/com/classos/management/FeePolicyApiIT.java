package com.classos.management;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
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

/** TASK-019: chính sách học phí (bất biến loại/giá, tiền là chuỗi số nguyên đồng) và gán cho ghi danh theo hiệu lực. */
class FeePolicyApiIT extends AbstractTenantIT {

	private static final String PASSWORD = "mat-khau-dung-123";
	private static final LocalDate TODAY = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));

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
	@DisplayName("Tạo/đọc chính sách: tiền là chuỗi số nguyên đồng kèm tiền tệ; lọc theo loại, trạng thái, tên; phân trang")
	void shouldCreateListAndGetPolicies() throws Exception {
		Response perSession = ownerA.post(policies(a), policy("Theo buổi 150k", "PER_SESSION", "150000", "Lớp thường"));
		assertThat(perSession.status()).isEqualTo(201);
		assertThat(perSession.<Object>json("$.amount")).isEqualTo("150000");
		assertThat(perSession.<String>json("$.currency")).isEqualTo("VND");
		assertThat(perSession.<String>json("$.type")).isEqualTo("PER_SESSION");
		assertThat(perSession.<String>json("$.status")).isEqualTo("ACTIVE");
		assertThat(ownerA.post(policies(a), policy("Tháng 1,2 triệu", "MONTHLY", "1200000.00", null)).<Object>json("$.amount")).isEqualTo("1200000");
		assertThat(ownerA.post(policies(a), policy("Tháng 2 triệu", "MONTHLY", "2000000", null)).status()).isEqualTo(201);

		String id = perSession.json("$.id");
		assertThat(ownerA.get(policies(a) + "/" + id).<Object>json("$.amount")).isEqualTo("150000");
		assertThat(ownerA.get(policies(a) + "/" + UUID.randomUUID()).status()).isEqualTo(404);
		assertThat(ownerA.get(policies(a) + "?type=MONTHLY").<Integer>json("$.totalItems")).isEqualTo(2);
		assertThat(ownerA.get(policies(a) + "?q=triệu").<Integer>json("$.totalItems")).isEqualTo(2);
		assertThat(ownerA.get(policies(a) + "?status=ARCHIVED").<Integer>json("$.totalItems")).isZero();
		assertThat(ownerA.get(policies(a) + "?type=KHAC").status()).isEqualTo(400);
		assertThat(ownerA.get(policies(a) + "?size=2&page=1").<List<Object>>json("$.items")).hasSize(1);
	}

	@Test
	@DisplayName("Dữ liệu sai: số tiền lẻ/âm/0/khoa học/quá lớn/không phải chuỗi số, thiếu loại, tên trống")
	void shouldValidatePolicy() throws Exception {
		for (String amount : List.of("0", "-5", "150000.5", "1e5", "abc", "", "1000000001", "1,500")) {
			assertThat(ownerA.post(policies(a), policy("X", "PER_SESSION", amount, null)).status()).as(amount).isEqualTo(400);
		}
		assertThat(ownerA.post(policies(a), "{\"name\":\"X\",\"type\":\"PER_SESSION\",\"amount\":150000}").status()).isIn(201, 400);
		assertThat(ownerA.post(policies(a), "{\"name\":\"X\",\"amount\":\"1000\"}").status()).isEqualTo(400);
		assertThat(ownerA.post(policies(a), policy("X", "THANG", "1000", null)).status()).isEqualTo(400);
		assertThat(ownerA.post(policies(a), policy(" ", "MONTHLY", "1000", null)).status()).isEqualTo(400);
		assertThat(ownerA.post(policies(a), policy("X", "MONTHLY", "1000", "n".repeat(501))).status()).isEqualTo(400);
	}

	@Test
	@DisplayName("Bất biến (BR-005): chỉ đổi được tên/ghi chú; mức giá và loại không đổi qua API lẫn SQL; khóa lạc quan; lưu trữ rồi không sửa")
	void shouldKeepPolicyCoreImmutable() throws Exception {
		Response created = ownerA.post(policies(a), policy("Gốc", "PER_SESSION", "150000", null));
		String id = created.json("$.id");
		int version = created.json("$.version");

		Response renamed = ownerA.patch(policies(a) + "/" + id, "{\"name\":\"Đổi tên\",\"note\":\"Ghi chú\",\"amount\":\"999\",\"type\":\"MONTHLY\",\"version\":" + version + "}");
		assertThat(renamed.status()).isEqualTo(200);
		assertThat(renamed.<String>json("$.name")).isEqualTo("Đổi tên");
		assertThat(renamed.<Object>json("$.amount")).isEqualTo("150000");
		assertThat(renamed.<String>json("$.type")).isEqualTo("PER_SESSION");
		assertThat(ownerA.patch(policies(a) + "/" + id, "{\"name\":\"Cũ\",\"version\":" + version + "}").status()).isEqualTo(409);

		String schema = "\"" + a.schema() + "\"";
		assertSqlRejected("UPDATE " + schema + ".fee_policies SET amount = 999 WHERE id = '" + id + "'");
		assertSqlRejected("UPDATE " + schema + ".fee_policies SET type = 'MONTHLY' WHERE id = '" + id + "'");
		TestPostgres.execute("UPDATE " + schema + ".fee_policies SET note = 'sửa trực tiếp' WHERE id = '" + id + "'");

		Response archived = ownerA.post(policies(a) + "/" + id + "/archive", "{}");
		assertThat(archived.<String>json("$.status")).isEqualTo("ARCHIVED");
		assertThat(ownerA.post(policies(a) + "/" + id + "/archive", "{}").status()).isEqualTo(409);
		assertThat(ownerA.patch(policies(a) + "/" + id, "{\"name\":\"X\",\"version\":" + archived.<Integer>json("$.version") + "}").status()).isEqualTo(409);
		assertThat(ownerA.post(policies(a) + "/" + id + "/restore", "{}").<String>json("$.status")).isEqualTo("ACTIVE");
	}

	@Test
	@DisplayName("Mọi thay đổi chính sách và gán chính sách đều ghi audit trong tenant")
	void shouldAuditFeeChanges() throws Exception {
		String policyId = ownerA.post(policies(a), policy("P", "PER_SESSION", "150000", null)).json("$.id");
		ownerA.post(policies(a) + "/" + policyId + "/archive", "{}");
		ownerA.post(policies(a) + "/" + policyId + "/restore", "{}");
		Enrolled e = enrolled();
		assertThat(ownerA.post(assignments(e), assign(policyId, TODAY.minusDays(20))).status()).isEqualTo(201);

		assertThat(auditActions()).containsExactly("fee.policy_created", "fee.policy_archived", "fee.policy_restored", "fee.policy_assigned");
		assertThat(auditNewValue("fee.policy_created")).isEqualTo("PER_SESSION:150000 VND");
		assertThat(auditNewValue("fee.policy_assigned")).isEqualTo(policyId + "@" + TODAY.minusDays(20));
	}

	@Test
	@DisplayName("Quyền: kế toán quản lý được; quản lý chỉ xem; giáo viên không thấy gì; chưa đăng nhập 401")
	void shouldEnforceRoles() throws Exception {
		String policyId = ownerA.post(policies(a), policy("P", "PER_SESSION", "150000", null)).json("$.id");
		Enrolled e = enrolled();
		grant(a, "kt@example.com", TenantRole.ACCOUNTANT);
		grant(a, "ql@example.com", TenantRole.MANAGER);
		grant(a, "gv@example.com", TenantRole.TEACHER);
		TestHttpClient accountant = loggedIn("kt@example.com");
		TestHttpClient manager = loggedIn("ql@example.com");
		TestHttpClient teacher = loggedIn("gv@example.com");

		assertThat(accountant.post(policies(a), policy("Của kế toán", "MONTHLY", "1000000", null)).status()).isEqualTo(201);
		assertThat(accountant.post(assignments(e), assign(policyId, TODAY.minusDays(20))).status()).isEqualTo(201);
		assertThat(manager.get(policies(a)).status()).isEqualTo(200);
		assertThat(manager.get(assignments(e)).status()).isEqualTo(200);
		assertThat(manager.post(policies(a), policy("Của quản lý", "MONTHLY", "1000000", null)).status()).isEqualTo(403);
		assertThat(manager.post(policies(a) + "/" + policyId + "/archive", "{}").status()).isEqualTo(403);
		assertThat(manager.post(assignments(e), assign(policyId, TODAY.minusDays(10))).status()).isEqualTo(403);
		assertThat(teacher.get(policies(a)).status()).isEqualTo(403);
		assertThat(teacher.get(assignments(e)).status()).isEqualTo(403);
		assertThat(new TestHttpClient(port).get(policies(a)).status()).isEqualTo(401);
	}

	@Test
	@DisplayName("Gán theo hiệu lực: gán lần đầu, đổi chính sách đóng dòng cũ vào ngày liền trước, lịch sử giữ nguyên mức giá cũ khi tạo chính sách mới")
	void shouldAssignWithHistory() throws Exception {
		String old = ownerA.post(policies(a), policy("Giá cũ", "PER_SESSION", "150000", null)).json("$.id");
		String newer = ownerA.post(policies(a), policy("Giá mới", "PER_SESSION", "180000", null)).json("$.id");
		Enrolled e = enrolled();

		assertThat(ownerA.get(assignments(e)).<List<Object>>json("$")).isEmpty();
		Response first = ownerA.post(assignments(e), assign(old, TODAY.minusDays(20)));
		assertThat(first.status()).isEqualTo(201);
		assertThat(first.<String>json("$.policyName")).isEqualTo("Giá cũ");
		assertThat(first.<Object>json("$.amount")).isEqualTo("150000");
		assertThat((Object) first.json("$.effectiveTo")).isNull();

		Response second = ownerA.post(assignments(e), assign(newer, TODAY.minusDays(10)));
		assertThat(second.status()).isEqualTo(201);
		List<String> from = ownerA.get(assignments(e)).json("$[*].effectiveFrom");
		List<String> to = ownerA.get(assignments(e)).json("$[*].effectiveTo");
		assertThat(from).containsExactly(TODAY.minusDays(10).toString(), TODAY.minusDays(20).toString());
		assertThat(to).containsExactly(null, TODAY.minusDays(11).toString());
		assertThat(ownerA.get(assignments(e)).<List<Object>>json("$[*].amount")).containsExactly("180000", "150000");

		// Lưu trữ chính sách cũ không làm đổi lịch sử.
		ownerA.post(policies(a) + "/" + old + "/archive", "{}");
		assertThat(ownerA.get(assignments(e)).<List<Object>>json("$[*].amount")).containsExactly("180000", "150000");
	}

	@Test
	@DisplayName("Điều kiện gán: ngày hiệu lực sau dòng hiện tại và không trước ngày ghi danh; chính sách phải tồn tại và đang hoạt động; ghi danh phải còn hiệu lực; đúng lớp")
	void shouldValidateAssignment() throws Exception {
		String p1 = ownerA.post(policies(a), policy("P1", "PER_SESSION", "150000", null)).json("$.id");
		String p2 = ownerA.post(policies(a), policy("P2", "MONTHLY", "1000000", null)).json("$.id");
		String archived = ownerA.post(policies(a), policy("Lưu trữ", "MONTHLY", "1000000", null)).json("$.id");
		ownerA.post(policies(a) + "/" + archived + "/archive", "{}");
		Enrolled e = enrolled();

		assertThat(ownerA.post(assignments(e), assign(p1, TODAY.minusDays(31))).status()).isEqualTo(400);
		assertThat(ownerA.post(assignments(e), assign(archived, TODAY.minusDays(20))).status()).isEqualTo(409);
		assertThat(ownerA.post(assignments(e), assign(UUID.randomUUID().toString(), TODAY.minusDays(20))).status()).isEqualTo(404);
		assertThat(ownerA.post(assignments(e), "{}").status()).isEqualTo(400);
		assertThat(ownerA.post(assignments(e), assign(p1, TODAY.minusDays(20))).status()).isEqualTo(201);
		assertThat(ownerA.post(assignments(e), assign(p2, TODAY.minusDays(20))).status()).isEqualTo(409);
		assertThat(ownerA.post(assignments(e), assign(p2, TODAY.minusDays(25))).status()).isEqualTo(409);
		assertThat(ownerA.post(assignments(e), assign(p2, TODAY.minusDays(19))).status()).isEqualTo(201);
		// Ngày vắng: hôm nay.
		assertThat(ownerA.post(assignments(e), "{\"feePolicyId\":\"" + p1 + "\"}").<String>json("$.effectiveFrom")).isEqualTo(TODAY.toString());

		String otherClass = activeClass("Lớp khác");
		assertThat(ownerA.get(classes(a) + "/" + otherClass + "/enrollments/" + e.enrollmentId + "/fee-policies").status()).isEqualTo(404);
		assertThat(ownerA.post(classes(a) + "/" + otherClass + "/enrollments/" + e.enrollmentId + "/fee-policies", assign(p1, TODAY.minusDays(1))).status()).isEqualTo(404);

		assertThat(ownerA.post(classes(a) + "/" + e.classId + "/enrollments/" + e.enrollmentId + "/end", "{}").status()).isEqualTo(200);
		assertThat(ownerA.post(assignments(e), assign(p2, TODAY.plusDays(1))).status()).isEqualTo(409);
		assertThat(ownerA.get(assignments(e)).status()).isEqualTo(200);
	}

	@Test
	@DisplayName("Hai lần gán đồng thời cùng ngày hiệu lực: đúng một thành công, ghi danh chỉ có một dòng đang mở")
	void shouldAllowOnlyOneConcurrentAssignment() throws Exception {
		String p1 = ownerA.post(policies(a), policy("P1", "PER_SESSION", "150000", null)).json("$.id");
		String p2 = ownerA.post(policies(a), policy("P2", "PER_SESSION", "160000", null)).json("$.id");
		Enrolled e = enrolled();
		TestHttpClient client1 = loggedIn("chu.a@example.com");
		TestHttpClient client2 = loggedIn("chu.a@example.com");
		ExecutorService pool = Executors.newFixedThreadPool(2);
		try {
			List<Callable<Integer>> calls = List.of(
					() -> client1.post(assignments(e), assign(p1, TODAY.minusDays(5))).status(),
					() -> client2.post(assignments(e), assign(p2, TODAY.minusDays(5))).status());
			List<Integer> statuses = new ArrayList<>();
			for (Future<Integer> result : pool.invokeAll(calls)) {
				statuses.add(result.get());
			}
			assertThat(statuses).containsExactlyInAnyOrder(201, 409);
			assertThat(((Number) TestPostgres.scalar("SELECT count(*) FROM \"" + a.schema() + "\".enrollment_fee_policies WHERE effective_to IS NULL")).intValue()).isEqualTo(1);
			assertThat(((Number) TestPostgres.scalar("SELECT count(*) FROM \"" + a.schema() + "\".enrollment_fee_policies")).intValue()).isEqualTo(1);
		}
		finally {
			pool.shutdownNow();
		}
	}

	@Test
	@DisplayName("Cách ly tenant: không đọc/gán chính sách hay ghi danh của tổ chức khác dù biết id")
	void shouldIsolateTenants() throws Exception {
		TestHttpClient ownerB = loggedIn("chu.b@example.com");
		String policyB = ownerB.post(policies(b), policy("Của B", "MONTHLY", "1000000", null)).json("$.id");
		String policyA = ownerA.post(policies(a), policy("Của A", "MONTHLY", "1000000", null)).json("$.id");
		Enrolled e = enrolled();

		assertThat(ownerA.get(policies(a) + "/" + policyB).status()).isEqualTo(404);
		assertThat(ownerA.post(assignments(e), assign(policyB, TODAY.minusDays(5))).status()).isEqualTo(404);
		assertThat(ownerA.post(policies(a) + "/" + policyB + "/archive", "{}").status()).isEqualTo(404);
		assertThat(ownerB.get(policies(b) + "/" + policyA).status()).isEqualTo(404);
		assertThat(ownerB.get("/api/v1/tenants/" + b.id() + "/classes/" + e.classId + "/enrollments/" + e.enrollmentId + "/fee-policies").status()).isEqualTo(404);
		assertThat(ownerA.get(policies(a) + "?size=100").<List<String>>json("$.items[*].name")).containsExactly("Của A");
	}

	@Test
	@DisplayName("DB tự bảo vệ: số tiền ≤ 0 hoặc quá trần, tiền tệ lạ, loại/trạng thái lạ, hai dòng đang mở, khoảng ngày ngược, trùng ngày bắt đầu")
	void shouldEnforceConstraintsInDatabase() throws Exception {
		String schema = "\"" + a.schema() + "\"";
		String insertPolicy = "INSERT INTO " + schema + ".fee_policies (name, type, amount, currency, status) VALUES ('P', %s)";
		TestPostgres.execute(String.format(insertPolicy, "'PER_SESSION', 150000, 'VND', 'ACTIVE'"));
		assertSqlRejected(String.format(insertPolicy, "'PER_SESSION', 0, 'VND', 'ACTIVE'"));
		assertSqlRejected(String.format(insertPolicy, "'PER_SESSION', -1, 'VND', 'ACTIVE'"));
		assertSqlRejected(String.format(insertPolicy, "'PER_SESSION', 1000000001, 'VND', 'ACTIVE'"));
		// Lưu ý: NUMERIC(14,0) LÀM TRÒN số lẻ khi ghi (150000.5 thành 150001) chứ không từ chối; số lẻ chỉ bị chặn ở lớp ứng dụng (FeeAmount, có test riêng).
		assertSqlRejected(String.format(insertPolicy, "'PER_SESSION', 150000, 'USD', 'ACTIVE'"));
		assertSqlRejected(String.format(insertPolicy, "'THANG', 150000, 'VND', 'ACTIVE'"));
		assertSqlRejected(String.format(insertPolicy, "'MONTHLY', 150000, 'VND', 'KHAC'"));

		String policyId = ownerA.post(policies(a), policy("P2", "MONTHLY", "1000000", null)).json("$.id");
		Enrolled e = enrolled();
		String insert = "INSERT INTO " + schema + ".enrollment_fee_policies (enrollment_id, fee_policy_id, effective_from, effective_to, created_by) VALUES ('"
				+ e.enrollmentId + "', '" + policyId + "', %s, '" + UUID.randomUUID() + "')";
		TestPostgres.execute(String.format(insert, "'2026-01-01', NULL"));
		assertSqlRejected(String.format(insert, "'2026-02-01', NULL"));
		assertSqlRejected(String.format(insert, "'2026-01-01', '2026-01-31'"));
		assertSqlRejected(String.format(insert, "'2026-03-01', '2026-02-01'"));
		TestPostgres.execute(String.format(insert, "'2025-01-01', '2025-12-31'"));
	}

	// ---------- Hỗ trợ ----------

	private record Enrolled(String classId, String enrollmentId) {
	}

	private Enrolled enrolled() throws Exception {
		String classId = activeClass("Toán");
		String studentId = ownerA.post(base(a) + "/students", "{\"fullName\":\"An\"}").json("$.id");
		Response response = ownerA.post(classes(a) + "/" + classId + "/enrollments",
				"{\"studentId\":\"" + studentId + "\",\"effectiveFrom\":\"" + TODAY.minusDays(30) + "\"}");
		assertThat(response.status()).isEqualTo(201);
		return new Enrolled(classId, response.json("$.id"));
	}

	private String assignments(Enrolled e) {
		return classes(a) + "/" + e.classId + "/enrollments/" + e.enrollmentId + "/fee-policies";
	}

	private static String policy(String name, String type, String amount, String note) {
		return "{\"name\":\"" + name + "\",\"type\":\"" + type + "\",\"amount\":\"" + amount + "\""
				+ (note == null ? "" : ",\"note\":\"" + note + "\"") + "}";
	}

	private static String assign(String policyId, LocalDate from) {
		return "{\"feePolicyId\":\"" + policyId + "\",\"effectiveFrom\":\"" + from + "\"}";
	}

	private String activeClass(String name) throws Exception {
		String id = ownerA.post(classes(a), "{\"name\":\"" + name + "\"}").json("$.id");
		assertThat(ownerA.post(classes(a) + "/" + id + "/status", "{\"target\":\"ACTIVE\"}").status()).isEqualTo(200);
		return id;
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

	private String auditNewValue(String action) throws SQLException {
		try (Connection connection = TestPostgres.connect(TestPostgres.TENANT_USER, TestPostgres.TENANT_PW);
				java.sql.PreparedStatement statement = connection.prepareStatement("SELECT new_value FROM \"" + a.schema() + "\".audit_events WHERE action = ?")) {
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

	private static String classes(ProvisionedTenant tenant) {
		return base(tenant) + "/classes";
	}

	private static String policies(ProvisionedTenant tenant) {
		return base(tenant) + "/fee-policies";
	}

}
