package com.classos.platform.identity;

import java.time.Clock;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.classos.security.SecurityProperties;

@Configuration(proxyBeanMethods = false)
@Profile("!migrate-platform")
@EnableConfigurationProperties(SecurityProperties.class)
class IdentityConfig {

	/** Đồng hồ tiêm vào được để kiểm thử; mọi thời điểm trong DB là timestamptz. */
	@Bean
	Clock clock() {
		return Clock.systemUTC();
	}

	/** Encoder mặc định của Spring Security (bcrypt, tiền tố {id}); {@code upgradeEncoding} cho phép đổi thuật toán sau này. */
	@Bean
	PasswordEncoder passwordEncoder() {
		return PasswordEncoderFactories.createDelegatingPasswordEncoder();
	}

}
