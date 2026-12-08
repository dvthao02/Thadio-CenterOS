package com.classos.identity.account;

import static com.classos.support.TestPostgres.PLATFORM_PW;
import static com.classos.support.TestPostgres.PLATFORM_USER;
import static com.classos.support.TestPostgres.TENANT_PW;
import static com.classos.support.TestPostgres.TENANT_USER;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.classos.support.TestPostgres;

/** Ràng buộc và quyền của migration V002 (users, credentials, sessions) trên PostgreSQL thật. */
class IdentityMigrationIT {

	private static final String INSUFFICIENT_PRIVILEGE = "42501";
	private static final String CHECK_VIOLATION = "23514";
	private static final String UNIQUE_VIOLATION = "23505";
	private static final String FK_VIOLATION = "23503";

	@BeforeEach
	void clearIdentity() throws SQLException {
		TestPostgres.clearIdentity();
	}

	@Test
	@DisplayName("User cần ít nhất email hoặc số điện thoại")
	void shouldRejectUserWithoutAnyIdentifier() {
		assertSqlState(PLATFORM_USER, PLATFORM_PW,
				"INSERT INTO platform.users (display_name, status) VALUES ('A', 'ACTIVE')", CHECK_VIOLATION);
	}

	@Test
	@DisplayName("Email phải chữ thường và đúng dạng; số điện thoại phải đúng E.164")
	void shouldRejectMalformedEmailAndPhone() {
		assertSqlState(PLATFORM_USER, PLATFORM_PW,
				"INSERT INTO platform.users (email, display_name, status) VALUES ('Hoa@Example.com', 'A', 'ACTIVE')", CHECK_VIOLATION);
		assertSqlState(PLATFORM_USER, PLATFORM_PW,
				"INSERT INTO platform.users (email, display_name, status) VALUES ('khong-hop-le', 'A', 'ACTIVE')", CHECK_VIOLATION);
		assertSqlState(PLATFORM_USER, PLATFORM_PW,
				"INSERT INTO platform.users (phone_e164, display_name, status) VALUES ('0901234567', 'A', 'ACTIVE')", CHECK_VIOLATION);
	}

	@Test
	@DisplayName("Email và số điện thoại mỗi loại là duy nhất; nhiều user không có email vẫn được (NULL không trùng)")
	void shouldEnforceUniquenessPerIdentifier() throws SQLException {
		TestPostgres.execute("INSERT INTO platform.users (email, display_name, status) VALUES ('a@example.com', 'A', 'ACTIVE')");
		TestPostgres.execute("INSERT INTO platform.users (phone_e164, display_name, status) VALUES ('+84901234567', 'B', 'ACTIVE')");
		TestPostgres.execute("INSERT INTO platform.users (phone_e164, display_name, status) VALUES ('+84901234568', 'C', 'ACTIVE')");

		assertSqlState(PLATFORM_USER, PLATFORM_PW,
				"INSERT INTO platform.users (email, display_name, status) VALUES ('a@example.com', 'D', 'ACTIVE')", UNIQUE_VIOLATION);
		assertSqlState(PLATFORM_USER, PLATFORM_PW,
				"INSERT INTO platform.users (phone_e164, display_name, status) VALUES ('+84901234567', 'E', 'ACTIVE')", UNIQUE_VIOLATION);
	}

	@Test
	@DisplayName("status không hợp lệ và tên hiển thị rỗng bị từ chối")
	void shouldRejectUnknownStatusAndEmptyDisplayName() {
		assertSqlState(PLATFORM_USER, PLATFORM_PW,
				"INSERT INTO platform.users (email, display_name, status) VALUES ('a@example.com', 'A', 'BANNED')", CHECK_VIOLATION);
		assertSqlState(PLATFORM_USER, PLATFORM_PW,
				"INSERT INTO platform.users (email, display_name, status) VALUES ('a@example.com', '', 'ACTIVE')", CHECK_VIOLATION);
	}

	@Test
	@DisplayName("Phiên cần user tồn tại, token_hash đúng 32 byte và hạn trượt không vượt hạn tuyệt đối")
	void shouldValidateSessionConstraints() throws SQLException {
		UUID userId = UUID.randomUUID();
		TestPostgres.execute("INSERT INTO platform.users (id, email, display_name, status) VALUES (?, 'a@example.com', 'A', 'ACTIVE')", userId);

		assertSqlState(PLATFORM_USER, PLATFORM_PW,
				"INSERT INTO platform.sessions (user_id, token_hash, expires_at, absolute_expires_at) VALUES ('"
						+ UUID.randomUUID() + "', sha256('x'::bytea), now(), now())", FK_VIOLATION);
		assertSqlState(PLATFORM_USER, PLATFORM_PW,
				"INSERT INTO platform.sessions (user_id, token_hash, expires_at, absolute_expires_at) VALUES ('"
						+ userId + "', '\\x0102'::bytea, now(), now())", CHECK_VIOLATION);
		assertSqlState(PLATFORM_USER, PLATFORM_PW,
				"INSERT INTO platform.sessions (user_id, token_hash, expires_at, absolute_expires_at) VALUES ('"
						+ userId + "', sha256('x'::bytea), now() + interval '2 days', now() + interval '1 day')", CHECK_VIOLATION);
	}

	@Test
	@DisplayName("Role platform đọc/ghi được các bảng định danh nhưng không có DELETE")
	void shouldGrantOnlyNeededPrivilegesToPlatformRole() throws SQLException {
		UUID userId = UUID.randomUUID();
		try (Connection connection = TestPostgres.connect(PLATFORM_USER, PLATFORM_PW);
				Statement statement = connection.createStatement()) {
			statement.executeUpdate("INSERT INTO platform.users (id, email, display_name, status) VALUES ('" + userId
					+ "', 'a@example.com', 'A', 'ACTIVE')");
			statement.executeUpdate("INSERT INTO platform.credentials (user_id, password_hash) VALUES ('" + userId + "', '{noop}x')");
			statement.executeUpdate("UPDATE platform.credentials SET failed_attempts = 1 WHERE user_id = '" + userId + "'");
		}

		for (String table : new String[] { "users", "credentials", "sessions" }) {
			assertSqlState(PLATFORM_USER, PLATFORM_PW, "DELETE FROM platform." + table, INSUFFICIENT_PRIVILEGE);
		}
	}

	@Test
	@DisplayName("Role platform không sửa được định danh người dùng, user_id của thông tin đăng nhập, hay token_hash của phiên")
	void shouldKeepIdentityColumnsImmutableForPlatformRole() throws SQLException {
		UUID userId = UUID.randomUUID();
		TestPostgres.execute("INSERT INTO platform.users (id, email, display_name, status) VALUES (?, 'a@example.com', 'A', 'ACTIVE')", userId);
		TestPostgres.execute("INSERT INTO platform.credentials (user_id, password_hash) VALUES (?, '{noop}x')", userId);
		TestPostgres.execute("INSERT INTO platform.sessions (user_id, token_hash, expires_at, absolute_expires_at) "
				+ "VALUES (?, sha256('x'::bytea), now() + interval '1 day', now() + interval '2 days')", userId);

		assertSqlState(PLATFORM_USER, PLATFORM_PW, "UPDATE platform.users SET email = 'b@example.com'", INSUFFICIENT_PRIVILEGE);
		assertSqlState(PLATFORM_USER, PLATFORM_PW, "UPDATE platform.users SET phone_e164 = '+84901234567'", INSUFFICIENT_PRIVILEGE);
		assertSqlState(PLATFORM_USER, PLATFORM_PW, "UPDATE platform.users SET display_name = 'B'", INSUFFICIENT_PRIVILEGE);
		// V014: trạng thái là cột duy nhất mở thêm, để quản trị khóa và mở tài khoản.
		try (Connection connection = TestPostgres.connect(PLATFORM_USER, PLATFORM_PW);
				Statement statement = connection.createStatement()) {
			assertThat(statement.executeUpdate("UPDATE platform.users SET status = 'DISABLED'")).isEqualTo(1);
		}
		assertSqlState(PLATFORM_USER, PLATFORM_PW, "UPDATE platform.sessions SET token_hash = sha256('y'::bytea)", INSUFFICIENT_PRIVILEGE);
		assertSqlState(PLATFORM_USER, PLATFORM_PW, "UPDATE platform.sessions SET user_id = gen_random_uuid()", INSUFFICIENT_PRIVILEGE);
	}

	@Test
	@DisplayName("Role tenant không đọc được bảng định danh")
	void shouldDenyTenantRoleAccessToIdentityTables() {
		for (String table : new String[] { "users", "credentials", "sessions" }) {
			assertSqlState(TENANT_USER, TENANT_PW, "SELECT * FROM platform." + table, INSUFFICIENT_PRIVILEGE);
		}
	}

	private static void assertSqlState(String user, String password, String sql, String expectedSqlState) {
		assertThatThrownBy(() -> {
			try (Connection connection = TestPostgres.connect(user, password);
					Statement statement = connection.createStatement()) {
				statement.execute(sql);
			}
		}).isInstanceOfSatisfying(SQLException.class, e -> assertThat(e.getSQLState()).isEqualTo(expectedSqlState));
	}

}
