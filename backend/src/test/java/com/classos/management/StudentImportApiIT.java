package com.classos.management;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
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

/** TASK-028: nhập học viên từ CSV (xem trước không ghi gì, nhập thật nguyên khối, idempotent, tái sử dụng người giám hộ, phân quyền, cô lập tenant). */
class StudentImportApiIT extends AbstractTenantIT {

	private static final String PASSWORD = "mat-khau-dung-123";
	private static final String HEADER = "Họ và tên,Ngày sinh,Số điện thoại,Email,Ghi chú,Tên người giám hộ,SĐT người giám hộ,Email người giám hộ,Quan hệ,Lớp,Ngày bắt đầu\n";

	@Value("${local.server.port}")
	private int port;

	@Autowired
	private UserService userService;

	@Autowired
	private MembershipService membershipService;

	private ProvisionedTenant a;
	private ProvisionedTenant b;
	private TestHttpClient ownerA;
	private String classId;

	@BeforeEach
	void setUp() throws Exception {
		TestPostgres.clearIdentity();
		TestPostgres.clearTenants();
		a = provisionTenant("to-chuc-a", "chu.a@example.com");
		b = provisionTenant("to-chuc-b", "chu.b@example.com");
		ownerA = loggedIn("chu.a@example.com");
		classId = ownerA.post(base(a) + "/classes", "{\"name\":\"Toán 9\"}").json("$.id");
		assertThat(ownerA.post(base(a) + "/classes/" + classId + "/status", "{\"target\":\"ACTIVE\"}").status()).isEqualTo(200);
	}

	@Test
	@DisplayName("Tệp mẫu tải về được: UTF-8 có BOM, có dòng tiêu đề đủ cột, và chính tệp mẫu xem trước được không lỗi cột")
	void shouldServeTemplate() throws Exception {
		Response template = ownerA.get(imports() + "/template.csv");
		assertThat(template.status()).isEqualTo(200);
		assertThat(template.contentType()).contains("text/csv");
		assertThat(template.body()).startsWith("﻿Họ và tên,Ngày sinh,Số điện thoại,Email,Ghi chú,Tên người giám hộ");

		Response preview = ownerA.postRaw(imports() + "/preview", template.body().getBytes(StandardCharsets.UTF_8), "text/csv");
		assertThat(preview.status()).isEqualTo(200);
		assertThat(preview.<Integer>json("$.totalRows")).isEqualTo(2);
		// Dòng mẫu thứ nhất xếp vào lớp "Toán 9" sẵn có nên hợp lệ; không có cột nào bị bỏ qua.
		assertThat(preview.<Integer>json("$.errorRows")).isZero();
		assertThat(preview.<List<String>>json("$.ignoredColumns")).isEmpty();
	}

	@Test
	@DisplayName("Xem trước báo từng dòng (OK, trùng, lỗi kèm lý do) và KHÔNG ghi gì vào dữ liệu")
	void shouldPreviewWithoutWriting() throws Exception {
		assertThat(ownerA.post(base(a) + "/students", "{\"fullName\":\"Lê Văn Có Sẵn\",\"birthDate\":\"2010-05-01\"}").status()).isEqualTo(201);
		String csv = HEADER
				+ "Nguyễn An,15/03/2012,,,,Nguyễn Thị Mai,0901112223,,Mẹ,Toán 9,\n"
				+ "lê văn có sẵn,2010-05-01,,,,,,,,,\n"
				+ "Trần Lỗi,31/02/2012,,,,,,,,,\n"
				+ ",01/01/2012,,,,,,,,,\n"
				+ "Phạm Sai Lớp,01/01/2012,,,,,,,,Lớp ma,\n"
				+ "Hoàng Sai Mail,01/01/2012,,khong-phai-mail,,,,,,,\n"
				+ "Vũ Quan Hệ Lạ,01/01/2012,,,,Cha Vũ,0903334445,,Thầy giáo,,\n"
				+ "Nguyễn An,15/03/2012,,,,,,,,,\n";

		Response preview = preview(csv);

		assertThat(preview.status()).isEqualTo(200);
		assertThat(preview.<Boolean>json("$.committed")).isFalse();
		assertThat(preview.<Integer>json("$.totalRows")).isEqualTo(8);
		assertThat(preview.<List<String>>json("$.rows[*].status")).as(preview.body()).containsExactly("OK", "DUPLICATE", "ERROR", "ERROR", "ERROR", "ERROR", "ERROR", "DUPLICATE");
		assertThat(preview.<Integer>json("$.okRows")).isEqualTo(1);
		assertThat(preview.<Integer>json("$.duplicateRows")).isEqualTo(2);
		assertThat(preview.<Integer>json("$.errorRows")).isEqualTo(5);
		assertThat(preview.<List<String>>json("$.rows[*].status")).containsExactly("OK", "DUPLICATE", "ERROR", "ERROR", "ERROR", "ERROR", "ERROR", "DUPLICATE");
		assertThat(preview.<List<Integer>>json("$.rows[*].row")).containsExactly(2, 3, 4, 5, 6, 7, 8, 9);
		assertThat(preview.<String>json("$.rows[0].guardian")).isEqualTo("NEW");
		assertThat(preview.<Integer>json("$.counts.students")).isEqualTo(1);
		assertThat(preview.<Integer>json("$.counts.guardians")).isEqualTo(1);
		assertThat(preview.<Integer>json("$.counts.enrollments")).isEqualTo(1);
		assertThat(preview.<String>json("$.rows[2].messages[0]")).contains("Ngày sinh").contains("31/02/2012");
		assertThat(preview.<String>json("$.rows[3].messages[0]")).contains("Thiếu họ tên");
		assertThat(preview.<String>json("$.rows[4].messages[0]")).contains("Không tìm thấy lớp");
		assertThat(preview.<String>json("$.rows[5].messages[0]")).contains("Email");
		assertThat(preview.<String>json("$.rows[6].messages[0]")).contains("Quan hệ");

		assertThat(ownerA.get(base(a) + "/students?size=100").<Integer>json("$.totalItems")).isEqualTo(1);
		assertThat(ownerA.get(base(a) + "/guardians?size=100").<Integer>json("$.totalItems")).isZero();
	}

	@Test
	@DisplayName("Nhập thật: tạo học viên, người giám hộ (anh chị em dùng chung một phụ huynh), liên kết chính và ghi danh; chạy lại cùng tệp thì không tạo thêm; có audit")
	void shouldImportAtomicallyAndIdempotently() throws Exception {
		String csv = HEADER
				+ "Nguyễn An,15/03/2012,,,Ghi chú 1,Nguyễn Thị Mai,0901112223,mai@example.com,Mẹ,Toán 9,01/09/2026\n"
				+ "Nguyễn Bình,02/05/2014,,,,Nguyễn Thị Mai,0901112223,,mẹ,Toán 9,\n"
				+ "Trần Cường,10/10/2013,0988777666,,,Trần Văn Dũng,0912345678,,Bố,,\n"
				+ "Lê Đạt,,,,,,,,,,\n";

		Response result = commit(csv, false);

		assertThat(result.status()).isEqualTo(200);
		assertThat(result.<Boolean>json("$.committed")).isTrue();
		assertThat(result.<Integer>json("$.counts.students")).isEqualTo(4);
		assertThat(result.<Integer>json("$.counts.guardians")).isEqualTo(2);
		assertThat(result.<Integer>json("$.counts.guardianLinks")).isEqualTo(3);
		assertThat(result.<Integer>json("$.counts.enrollments")).isEqualTo(2);

		Response students = ownerA.get(base(a) + "/students?size=100");
		assertThat(students.<Integer>json("$.totalItems")).isEqualTo(4);
		String an = students.<List<String>>json("$.items[?(@.fullName=='Nguyễn An')].id").get(0);
		String binh = students.<List<String>>json("$.items[?(@.fullName=='Nguyễn Bình')].id").get(0);
		assertThat(students.<List<String>>json("$.items[?(@.fullName=='Nguyễn An')].note")).containsExactly("Ghi chú 1");
		assertThat(ownerA.get(base(a) + "/guardians?size=100").<Integer>json("$.totalItems")).isEqualTo(2);

		Response anGuardians = ownerA.get(base(a) + "/students/" + an + "/guardians");
		assertThat(anGuardians.<List<String>>json("$[*].fullName")).containsExactly("Nguyễn Thị Mai");
		assertThat(anGuardians.<List<String>>json("$[*].relationship")).containsExactly("MOTHER");
		assertThat(anGuardians.<List<Boolean>>json("$[*].isPrimary")).containsExactly(true);
		assertThat(ownerA.get(base(a) + "/students/" + binh + "/guardians").<List<String>>json("$[*].guardianId"))
				.isEqualTo(anGuardians.<List<String>>json("$[*].guardianId"));
		Response anEnrollments = ownerA.get(base(a) + "/students/" + an + "/enrollments");
		assertThat(anEnrollments.<List<String>>json("$[*].effectiveFrom")).containsExactly("2026-09-01");
		assertThat(ownerA.get(base(a) + "/classes/" + classId + "/enrollments").<Integer>json("$.length()")).isEqualTo(2);
		assertThat(auditActions()).contains("student.imported");

		// Chạy lại đúng tệp đó: mọi dòng là trùng, không tạo thêm gì.
		Response again = commit(csv, false);
		assertThat(again.status()).isEqualTo(200);
		assertThat(again.<Integer>json("$.okRows")).isZero();
		assertThat(again.<Integer>json("$.duplicateRows")).isEqualTo(4);
		assertThat(again.<Integer>json("$.counts.students")).isZero();
		assertThat(ownerA.get(base(a) + "/students?size=100").<Integer>json("$.totalItems")).isEqualTo(4);
		assertThat(ownerA.get(base(a) + "/guardians?size=100").<Integer>json("$.totalItems")).isEqualTo(2);
	}

	@Test
	@DisplayName("Tệp có dòng lỗi: mặc định không nhập gì (400); skipInvalid=true chỉ nhập dòng hợp lệ")
	void shouldRejectOrSkipInvalidRows() throws Exception {
		String csv = HEADER + "Học viên tốt,01/01/2012,,,,,,,,,\n" + "Học viên lỗi,không-phải-ngày,,,,,,,,,\n";

		Response rejected = commit(csv, false);
		assertThat(rejected.status()).isEqualTo(400);
		assertThat(rejected.<String>json("$.code")).isEqualTo("VALIDATION_FAILED");
		assertThat(ownerA.get(base(a) + "/students?size=100").<Integer>json("$.totalItems")).isZero();

		Response skipped = commit(csv, true);
		assertThat(skipped.status()).isEqualTo(200);
		assertThat(skipped.<Integer>json("$.counts.students")).isEqualTo(1);
		assertThat(skipped.<Integer>json("$.errorRows")).isEqualTo(1);
		assertThat(ownerA.get(base(a) + "/students?size=100").<List<String>>json("$.items[*].fullName")).containsExactly("Học viên tốt");
	}

	@Test
	@DisplayName("Định dạng Excel Việt Nam: BOM, dấu chấm phẩy, ô trong nháy kép có dấu phẩy, tên cột có/không dấu, SĐT mất số 0 đầu, +84; cột lạ bị bỏ qua và báo lại")
	void shouldReadExcelStyleCsv() throws Exception {
		String csv = "﻿Họ tên;NGÀY SINH;Sđt;Phụ huynh;SDT phu huynh;Quan he;Cột lạ\r\n"
				+ "\"Nguyễn, Văn Em\";20/11/2011;912345678;\"Nguyễn \"\"Mẹ\"\" Lan\";+84 903 334 445;Má;x\r\n";

		Response result = commit(csv, false);

		assertThat(result.status()).isEqualTo(200);
		assertThat(result.<List<String>>json("$.ignoredColumns")).containsExactly("Cột lạ");
		Response students = ownerA.get(base(a) + "/students?size=100");
		assertThat(students.<List<String>>json("$.items[*].fullName")).containsExactly("Nguyễn, Văn Em");
		assertThat(students.<List<String>>json("$.items[*].phone")).containsExactly("0912345678");
		Response guardians = ownerA.get(base(a) + "/guardians?size=100");
		assertThat(guardians.<List<String>>json("$.items[*].fullName")).containsExactly("Nguyễn \"Mẹ\" Lan");
		assertThat(guardians.<List<String>>json("$.items[*].phone")).containsExactly("0903334445");
	}

	@Test
	@DisplayName("Người giám hộ đã có trong hệ thống được tái sử dụng khi trùng số điện thoại (kể cả khác cách viết); người đã lưu trữ thì không")
	void shouldReuseExistingGuardianByPhone() throws Exception {
		String existing = ownerA.post(base(a) + "/guardians", "{\"fullName\":\"Phụ huynh cũ\",\"phone\":\"0901112223\"}").json("$.id");
		String archived = ownerA.post(base(a) + "/guardians", "{\"fullName\":\"Đã lưu trữ\",\"phone\":\"0977000111\"}").json("$.id");
		ownerA.post(base(a) + "/guardians/" + archived + "/archive", "{}");

		Response result = commit(HEADER + "Học viên 1,01/01/2012,,,,Tên khác,0901 112 223,,Bố,,\n" + "Học viên 2,01/01/2013,,,,Tên mới,0977000111,,Bố,,\n", false);

		assertThat(result.status()).isEqualTo(200);
		assertThat(result.<Integer>json("$.counts.guardians")).isEqualTo(1);
		assertThat(result.<List<String>>json("$.rows[*].guardian")).containsExactly("EXISTING", "NEW");
		String student1 = ownerA.get(base(a) + "/students?q=" + java.net.URLEncoder.encode("Học viên 1", StandardCharsets.UTF_8)).<String>json("$.items[0].id");
		assertThat(ownerA.get(base(a) + "/students/" + student1 + "/guardians").<List<String>>json("$[*].guardianId")).containsExactly(existing);
		assertThat(ownerA.get(base(a) + "/guardians?status=ACTIVE&size=100").<Integer>json("$.totalItems")).isEqualTo(2);
	}

	@Test
	@DisplayName("Lớp không nhận ghi danh (đã hoàn thành) hoặc trùng tên giữa hai lớp báo lỗi đúng dòng thay vì ghi danh nhầm")
	void shouldReportClassProblems() throws Exception {
		String done = ownerA.post(base(a) + "/classes", "{\"name\":\"Lớp xong\"}").json("$.id");
		ownerA.post(base(a) + "/classes/" + done + "/status", "{\"target\":\"ACTIVE\"}");
		ownerA.post(base(a) + "/classes/" + done + "/status", "{\"target\":\"COMPLETED\"}");
		ownerA.post(base(a) + "/classes", "{\"name\":\"toán 9\"}");

		Response preview = preview(HEADER + "A,01/01/2012,,,,,,,,Lớp xong,\n" + "B,01/01/2012,,,,,,,,Toán 9,\n");

		assertThat(preview.<List<String>>json("$.rows[*].status")).containsExactly("ERROR", "ERROR");
		assertThat(preview.<String>json("$.rows[0].messages[0]")).contains("COMPLETED");
		assertThat(preview.<String>json("$.rows[1].messages[0]")).contains("nhiều lớp trùng tên");
	}

	@Test
	@DisplayName("Đầu vào xấu: thiếu cột họ tên, tệp trống, sai mã hóa, nháy chưa đóng, quá nhiều dòng, sai Content-Type, quá lớn")
	void shouldRejectMalformedFiles() throws Exception {
		assertThat(preview("Tên lạ,Cột khác\nA,B\n").status()).isEqualTo(400);
		assertThat(ownerA.postRaw(imports() + "/preview", new byte[0], "text/csv").status()).isEqualTo(400);
		assertThat(ownerA.postRaw(imports() + "/preview", new byte[] { (byte) 0xFF, (byte) 0xFE, 0x41, 0x00 }, "text/csv").status()).isEqualTo(400);
		assertThat(preview(HEADER + "\"chưa đóng,01/01/2012\n").status()).isEqualTo(400);
		assertThat(preview("Họ và tên,Họ tên\nA,B\n").status()).isEqualTo(400);

		StringBuilder many = new StringBuilder("Họ và tên\n");
		for (int i = 0; i < 2001; i++) {
			many.append("HV ").append(i).append('\n');
		}
		assertThat(preview(many.toString()).status()).isEqualTo(400);
		assertThat(ownerA.postRaw(imports() + "/preview", "x".repeat(1_048_577).getBytes(StandardCharsets.UTF_8), "text/csv").status()).isEqualTo(400);
		assertThat(ownerA.post(imports() + "/preview", "{\"a\":1}").status()).isEqualTo(415);
		assertThat(ownerA.get(base(a) + "/students?size=100").<Integer>json("$.totalItems")).isZero();
	}

	@Test
	@DisplayName("Phân quyền: chưa đăng nhập 401; giáo viên và kế toán 403; dữ liệu nhập chỉ nằm trong tổ chức của người nhập")
	void shouldProtectImport() throws Exception {
		grant(a, "gv@example.com", TenantRole.TEACHER);
		grant(a, "kt@example.com", TenantRole.ACCOUNTANT);
		byte[] csv = (HEADER + "Học viên,01/01/2012,,,,,,,,,\n").getBytes(StandardCharsets.UTF_8);

		TestHttpClient anonymous = new TestHttpClient(port);
		anonymous.get("/api/v1/auth/csrf");
		assertThat(anonymous.postRaw(imports() + "/preview", csv, "text/csv").status()).isEqualTo(401);
		for (String email : List.of("gv@example.com", "kt@example.com")) {
			TestHttpClient client = loggedIn(email);
			assertThat(client.postRaw(imports() + "/preview", csv, "text/csv").status()).as(email).isEqualTo(403);
			assertThat(client.postRaw(imports(), csv, "text/csv").status()).as(email).isEqualTo(403);
			assertThat(client.get(imports() + "/template.csv").status()).as(email).isEqualTo(403);
		}

		assertThat(ownerA.postRaw(imports(), csv, "text/csv").status()).isEqualTo(200);
		TestHttpClient ownerB = loggedIn("chu.b@example.com");
		assertThat(ownerB.get(base(b) + "/students?size=100").<Integer>json("$.totalItems")).isZero();
		assertThat(ownerB.postRaw(base(a) + "/imports/students/preview", csv, "text/csv").status()).isIn(403, 404);
		// Cùng học viên nhập ở tổ chức B không bị coi là trùng với tổ chức A.
		assertThat(ownerB.postRaw(base(b) + "/imports/students", csv, "text/csv").<Integer>json("$.counts.students")).isEqualTo(1);
	}

	// ---------- Hỗ trợ ----------

	private Response preview(String csv) throws Exception {
		return ownerA.postRaw(imports() + "/preview", csv.getBytes(StandardCharsets.UTF_8), "text/csv");
	}

	private Response commit(String csv, boolean skipInvalid) throws Exception {
		return ownerA.postRaw(imports() + (skipInvalid ? "?skipInvalid=true" : ""), csv.getBytes(StandardCharsets.UTF_8), "text/csv");
	}

	private List<String> auditActions() throws SQLException {
		List<String> actions = new ArrayList<>();
		try (Connection connection = TestPostgres.connect(TestPostgres.TENANT_USER, TestPostgres.TENANT_PW);
				Statement statement = connection.createStatement();
				ResultSet resultSet = statement.executeQuery("SELECT action FROM \"" + a.schema() + "\".audit_events ORDER BY occurred_at, id")) {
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

	private String imports() {
		return base(a) + "/imports/students";
	}

}
