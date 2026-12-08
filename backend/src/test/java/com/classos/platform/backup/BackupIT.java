package com.classos.platform.backup;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Duration;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;

import com.classos.identity.account.UserService;
import com.classos.support.AbstractTenantIT;
import com.classos.support.RbacFixtures;
import com.classos.support.TestHttpClient;
import com.classos.support.TestHttpClient.Response;
import com.classos.support.TestPostgres;

/** Sao lưu theo yêu cầu: API chỉ ghi yêu cầu, worker chạy pg_dump thật trong container bằng role classos_migration. */
class BackupIT extends AbstractTenantIT {

	private static final String PASSWORD = "mat-khau-dung-123";
	private static final String URL = "/api/v1/platform/backups";

	@Value("${local.server.port}")
	private int port;

	@Autowired
	private UserService userService;

	@Autowired
	private BackupMapper mapper;

	@TempDir
	private Path directory;

	private TestHttpClient admin;

	@BeforeEach
	void setUp() throws Exception {
		TestPostgres.clearIdentity();
		TestPostgres.clearTenants();
		UUID adminId = userService.createUser("admin@example.com", null, "Quản trị", PASSWORD).getId();
		RbacFixtures.grantPlatformAdmin(adminId);
		admin = loggedIn("admin@example.com");
	}

	@Test
	@DisplayName("Yêu cầu từ web được worker chạy thành tệp pg_dump đọc được, gồm schema platform và schema tổ chức, kèm SHA-256 đúng")
	void shouldBackUpOnRequest() throws Exception {
		ProvisionedTenant tenant = provisionTenant("to-chuc-a", "chu.a@example.com");
		Response before = admin.get(URL);
		assertThat(before.<Boolean>json("$.stale")).isTrue();

		Response requested = admin.post(URL, "{}");
		assertThat(requested.status()).isEqualTo(201);
		assertThat(requested.<String>json("$.status")).isEqualTo("REQUESTED");
		assertThat(admin.post(URL, "{}").status()).isEqualTo(409);

		assertThat(worker(directory.toString(), inContainer()).runNext(() -> { })).isTrue();

		Response after = admin.get(URL);
		assertThat(after.<String>json("$.items[0].status")).as(after.body()).isEqualTo("SUCCEEDED");
		String fileName = after.json("$.items[0].fileName");
		assertThat(fileName).matches("classos-\\d{8}-\\d{6}-web\\.dump");
		assertThat(after.body()).doesNotContain(directory.getFileName().toString());
		assertThat(after.<Boolean>json("$.stale")).isFalse();
		assertThat(after.<String>json("$.items[0].requestedByName")).isEqualTo("Quản trị");

		Path dump = directory.resolve(fileName);
		assertThat(after.<Integer>json("$.items[0].sizeBytes")).isEqualTo((int) Files.size(dump));
		String sha = HexFormat.of().withUpperCase().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(dump)));
		assertThat(Files.readString(directory.resolve(fileName + ".sha256"))).startsWith(sha);
		assertThat(TestPostgres.listDump(dump)).contains("TABLE DATA platform users", "TABLE DATA " + tenant.schema() + " students");
		assertThat(files()).containsExactlyInAnyOrder(fileName, fileName + ".sha256");
		assertThat(((Number) TestPostgres.scalar("SELECT count(*) FROM platform.audit_events WHERE action = 'backup.requested'")).intValue()).isEqualTo(1);
		assertThat(worker(directory.toString(), inContainer()).runNext(() -> { })).isFalse();
	}

	@Test
	@DisplayName("Chưa cấu hình, lệnh sai hoặc pg_dump lỗi thì ghi mã lỗi, không để lại tệp .dump; yêu cầu sau vẫn gửi được")
	void shouldRecordFailures() throws Exception {
		assertThat(admin.post(URL, "{}").status()).isEqualTo(201);
		worker("", inContainer()).runNext(() -> { });
		assertThat(admin.get(URL).<String>json("$.items[0].errorCode")).isEqualTo("NOT_CONFIGURED");

		assertThat(admin.post(URL, "{}").status()).isEqualTo(201);
		worker(directory.toString(), List.of("lenh-khong-ton-tai")).runNext(() -> { });
		assertThat(admin.get(URL).<String>json("$.items[0].errorCode")).isEqualTo("DUMP_FAILED");

		assertThat(admin.post(URL, "{}").status()).isEqualTo(201);
		List<String> wrongDatabaseCommand = List.of("docker", "exec", "-e", "PGPASSWORD", TestPostgres.containerId(), "pg_dump", "--schema=khong_co");
		worker(directory.toString(), wrongDatabaseCommand).runNext(() -> { });
		Response failed = admin.get(URL);
		assertThat(failed.<String>json("$.items[0].status")).isEqualTo("FAILED");
		assertThat(failed.<Boolean>json("$.stale")).isTrue();
		assertThat(files()).isEmpty();
	}

	@Test
	@DisplayName("Lần đang chạy mà worker đã chết thì được đánh dấu gián đoạn, không chặn yêu cầu mới mãi")
	void shouldReleaseInterruptedRun() throws Exception {
		TestPostgres.execute("INSERT INTO platform.backup_runs (source, status, started_at) VALUES ('WEB', 'RUNNING', now() - interval '2 hours')");
		assertThat(admin.post(URL, "{}").status()).isEqualTo(409);

		worker("", inContainer()).runNext(() -> { });

		assertThat(((Number) TestPostgres.scalar("SELECT count(*) FROM platform.backup_runs WHERE error_code = 'INTERRUPTED'")).intValue()).isEqualTo(1);
		assertThat(admin.post(URL, "{}").status()).isEqualTo(201);
	}

	@Test
	@DisplayName("Chỉ quản trị platform; không có đường tải tệp; runtime không xóa được và không tự đánh dấu đã khôi phục thử")
	void shouldGuard() throws Exception {
		userService.createUser("thuong@example.com", null, "Người thường", PASSWORD);
		TestHttpClient user = loggedIn("thuong@example.com");
		assertThat(user.get(URL).status()).isEqualTo(403);
		assertThat(user.post(URL, "{}").status()).isEqualTo(403);
		assertThat(new TestHttpClient(port).get(URL).status()).isEqualTo(401);
		assertThat(admin.get(URL + "?size=101").status()).isEqualTo(400);
		assertThat(admin.get(URL + "/" + UUID.randomUUID()).status()).isNotEqualTo(200);

		try (Connection runtime = TestPostgres.connect(TestPostgres.PLATFORM_USER, TestPostgres.PLATFORM_PW);
				java.sql.Statement statement = runtime.createStatement()) {
			assertThatThrownBy(() -> statement.executeUpdate("DELETE FROM platform.backup_runs")).isInstanceOf(SQLException.class)
					.hasMessageContaining("permission denied");
			assertThatThrownBy(() -> statement.executeUpdate("UPDATE platform.backup_runs SET restore_checked_at = now()")).isInstanceOf(SQLException.class)
					.hasMessageContaining("permission denied");
		}
	}

	private static List<String> inContainer() {
		return List.of("docker", "exec", "-e", "PGPASSWORD", TestPostgres.containerId(), "pg_dump");
	}

	/** Worker thật với cấu hình như môi trường dev: pg_dump chạy trong container, nối tới chính nó. */
	private BackupWorker worker(String target, List<String> command) {
		BackupProperties properties = new BackupProperties(target, command, "localhost", "5432", Duration.ofMinutes(2));
		return new BackupWorker(mapper, properties, Clock.systemUTC(), TestPostgres.jdbcUrl(), TestPostgres.MIGRATION_USER, TestPostgres.MIGRATION_PW);
	}

	private List<String> files() throws IOException {
		try (Stream<Path> entries = Files.list(directory)) {
			return entries.map(path -> path.getFileName().toString()).toList();
		}
	}

	private TestHttpClient loggedIn(String identifier) throws Exception {
		TestHttpClient client = new TestHttpClient(port);
		client.get("/api/v1/auth/csrf");
		assertThat(client.post("/api/v1/auth/login", "{\"identifier\":\"" + identifier + "\",\"password\":\"" + PASSWORD + "\"}").status()).isEqualTo(200);
		return client;
	}

}
