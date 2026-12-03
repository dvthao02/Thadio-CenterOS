package com.classos.platform.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.SQLException;

import javax.sql.DataSource;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

import com.classos.ClassOsApplication;
import com.classos.support.TestPostgres;

/** Profile create-user phải khởi động được không cần web server, tạo đúng một tài khoản rồi thoát. */
class CreateUserRunnerIT {

	@BeforeEach
	void clear() throws SQLException {
		TestPostgres.clearIdentity();
	}

	@Test
	@DisplayName("Profile create-user tạo tài khoản đăng nhập được, không dựng web server")
	void shouldCreateUserWhenCreateUserProfileActive() throws SQLException {
		SpringApplication application = new SpringApplicationBuilder(ClassOsApplication.class)
				.profiles("create-user")
				.build();

		try (ConfigurableApplicationContext context = application.run(
				"--classos.db.platform.jdbc-url=" + TestPostgres.jdbcUrl(),
				"--classos.db.platform.username=" + TestPostgres.PLATFORM_USER,
				"--classos.db.platform.password=" + TestPostgres.PLATFORM_PW,
				"--classos.new-user.email=Dev@Example.com",
				"--classos.new-user.display-name=Tài khoản thử",
				"--classos.new-user.password=mat-khau-dev-123")) {
			assertThat(context.getBeanNamesForType(DataSource.class)).isNotEmpty();
			assertThat(context).isNotInstanceOf(org.springframework.web.context.WebApplicationContext.class);
		}

		assertThat(TestPostgres.scalar("SELECT display_name FROM platform.users WHERE email = 'dev@example.com'"))
				.isEqualTo("Tài khoản thử");
		assertThat(((Number) TestPostgres.scalar("SELECT count(*) FROM platform.credentials")).intValue()).isEqualTo(1);
	}

	@Test
	@DisplayName("Cờ quản trị platform: bật cả hai cờ thì tài khoản mới là PLATFORM_ADMIN và có audit")
	void shouldGrantPlatformAdminWhenBothFlagsSet() throws SQLException {
		run("--classos.new-user.platform-admin=true", "--classos.allow-platform-admin-creation=true");

		assertThat(((Number) TestPostgres.scalar("SELECT count(*) FROM platform.user_platform_roles r JOIN platform.users u ON u.id = r.user_id "
				+ "WHERE u.email = 'dev@example.com' AND r.role_code = 'PLATFORM_ADMIN'")).intValue()).isEqualTo(1);
		assertThat(((Number) TestPostgres.scalar("SELECT count(*) FROM platform.audit_events WHERE action = 'platform_admin.granted'")).intValue())
				.isEqualTo(1);
	}

	@Test
	@DisplayName("Thiếu cờ cho phép: dừng lỗi và KHÔNG tạo tài khoản nào")
	void shouldRefuseAndCreateNothingWhenAllowFlagMissing() throws SQLException {
		assertThatThrownBy(() -> run("--classos.new-user.platform-admin=true"))
				.hasStackTraceContaining("CLASSOS_ALLOW_PLATFORM_ADMIN_CREATION");

		assertThat(((Number) TestPostgres.scalar("SELECT count(*) FROM platform.users")).intValue()).isZero();
		assertThat(((Number) TestPostgres.scalar("SELECT count(*) FROM platform.user_platform_roles")).intValue()).isZero();
	}

	@Test
	@DisplayName("Không đặt cờ quản trị: tài khoản thường, dù cờ cho phép đang bật")
	void shouldNotGrantPlatformAdminByDefault() throws SQLException {
		run("--classos.allow-platform-admin-creation=true");

		assertThat(((Number) TestPostgres.scalar("SELECT count(*) FROM platform.users")).intValue()).isEqualTo(1);
		assertThat(((Number) TestPostgres.scalar("SELECT count(*) FROM platform.user_platform_roles")).intValue()).isZero();
	}

	private static void run(String... extraArgs) {
		SpringApplication application = new SpringApplicationBuilder(ClassOsApplication.class)
				.profiles("create-user")
				.build();
		java.util.List<String> args = new java.util.ArrayList<>(java.util.List.of(
				"--classos.db.platform.jdbc-url=" + TestPostgres.jdbcUrl(),
				"--classos.db.platform.username=" + TestPostgres.PLATFORM_USER,
				"--classos.db.platform.password=" + TestPostgres.PLATFORM_PW,
				"--classos.new-user.email=Dev@Example.com",
				"--classos.new-user.display-name=Tài khoản thử",
				"--classos.new-user.password=mat-khau-dev-123"));
		args.addAll(java.util.List.of(extraArgs));
		try (ConfigurableApplicationContext context = application.run(args.toArray(String[]::new))) {
			// Chạy xong tự thoát; đóng context ở đây.
		}
	}

}
