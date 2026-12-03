package com.classos.platform.identity;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

/**
 * Tạo một tài khoản rồi thoát (profile {@code create-user}). Chỉ dùng ở môi trường dev/vận hành có kiểm soát, vì chưa có
 * đăng ký công khai (số điện thoại chưa xác minh được). Thông tin lấy từ biến môi trường, không nhận qua tham số dòng lệnh
 * thông thường để mật khẩu không nằm trong lịch sử shell:
 * CLASSOS_NEW_USER_EMAIL, CLASSOS_NEW_USER_PHONE (ít nhất một), CLASSOS_NEW_USER_DISPLAY_NAME, CLASSOS_NEW_USER_PASSWORD.
 * <p>
 * Muốn tài khoản mới là quản trị platform: đặt {@code CLASSOS_NEW_USER_PLATFORM_ADMIN=true} <b>và</b>
 * {@code CLASSOS_ALLOW_PLATFORM_ADMIN_CREATION=true}. Thiếu cờ cho phép thì dừng trước khi tạo gì cả, để một biến
 * môi trường sót lại không vô tình sinh ra quản trị viên.
 */
@Component
@Profile("create-user")
class CreateUserRunner implements CommandLineRunner {

	private static final Logger log = LoggerFactory.getLogger(CreateUserRunner.class);

	private final UserService userService;
	private final Environment environment;

	CreateUserRunner(UserService userService, Environment environment) {
		this.userService = userService;
		this.environment = environment;
	}

	@Override
	public void run(String... args) {
		boolean platformAdmin = environment.getProperty("classos.new-user.platform-admin", Boolean.class, false);
		if (platformAdmin && !environment.getProperty("classos.allow-platform-admin-creation", Boolean.class, false)) {
			throw new IllegalStateException(
					"Tạo quản trị platform cần đặt CLASSOS_ALLOW_PLATFORM_ADMIN_CREATION=true. Chưa tạo tài khoản nào.");
		}
		User user = userService.createUser(
				environment.getProperty("classos.new-user.email"),
				environment.getProperty("classos.new-user.phone"),
				environment.getProperty("classos.new-user.display-name"),
				environment.getProperty("classos.new-user.password"));
		// Không in email, số điện thoại hay mật khẩu ra log.
		log.info("Đã tạo tài khoản, id={}", user.getId());
		if (platformAdmin) {
			userService.grantPlatformAdmin(user.getId());
			log.info("Đã cấp quyền quản trị platform cho tài khoản id={}", user.getId());
		}
	}

}
