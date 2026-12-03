package com.classos;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

// Không dùng người dùng mặc định tự sinh của Spring Boot (in mật khẩu ngẫu nhiên ra log): đăng nhập do AuthService xử lý.
@SpringBootApplication(exclude = org.springframework.boot.security.autoconfigure.UserDetailsServiceAutoConfiguration.class)
public class ClassOsApplication {

	public static void main(String[] args) {
		SpringApplication.run(ClassOsApplication.class, args);
	}

}
