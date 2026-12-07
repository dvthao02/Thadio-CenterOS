package com.classos.support;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * Nền cho test tích hợp cần cả ứng dụng: trỏ pool runtime platform vào PostgreSQL của Testcontainers.
 * Mọi lớp kế thừa dùng chung một ngữ cảnh Spring (được cache) nên chỉ khởi động ứng dụng một lần.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
public abstract class AbstractIntegrationTest {

	@DynamicPropertySource
	static void databaseProperties(DynamicPropertyRegistry registry) {
		registry.add("classos.db.platform.jdbc-url", TestPostgres::jdbcUrl);
		registry.add("classos.db.platform.username", () -> TestPostgres.PLATFORM_USER);
		registry.add("classos.db.platform.password", () -> TestPostgres.PLATFORM_PW);
		registry.add("classos.db.tenant.jdbc-url", TestPostgres::jdbcUrl);
		registry.add("classos.db.tenant.username", () -> TestPostgres.TENANT_USER);
		registry.add("classos.db.tenant.password", () -> TestPostgres.TENANT_PW);
		// Bật các bean worker tạo schema (production chỉ bật ở profile provision-worker, API runtime không có credential DDL).
		registry.add("classos.provisioning.enabled", () -> "true");
		registry.add("classos.db.url", TestPostgres::jdbcUrl);
		registry.add("classos.db.migration-user", () -> TestPostgres.MIGRATION_USER);
		registry.add("classos.db.migration-password", () -> TestPostgres.MIGRATION_PW);
		// Khóa AES-256 giả (32 byte) chỉ dùng cho test, để bật tính năng MFA.
		registry.add("classos.security.mfa-secret-key", () -> "dGVzdC1tZmEta2V5LTMyLWJ5dGVzLWxvbmctb2shISE=");
	}

}
