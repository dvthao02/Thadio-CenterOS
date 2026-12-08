package com.classos.security;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.PropertySource;
import org.springframework.core.io.ClassPathResource;

class ProdProfileTest {

	@Test
	@DisplayName("Profile prod bắt buộc MFA cho quản trị platform và cookie Secure")
	void shouldHardenProductionProfile() throws Exception {
		PropertySource<?> prod = new YamlPropertySourceLoader().load("prod", new ClassPathResource("application-prod.yml")).get(0);

		assertThat(prod.getProperty("classos.security.require-platform-mfa")).isEqualTo(true);
		assertThat(prod.getProperty("classos.security.cookie-secure")).isEqualTo(true);
	}

}
