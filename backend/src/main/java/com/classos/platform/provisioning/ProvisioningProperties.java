package com.classos.platform.provisioning;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Cấu hình worker tạo schema (tiền tố {@code classos.provisioning}). {@code enabled} mặc định tắt: API chạy bình thường
 * không nạp worker và không bao giờ cần credential DDL. Profile {@code provision-worker} bật nó.
 */
@ConfigurationProperties("classos.provisioning")
public record ProvisioningProperties(
		@DefaultValue("false") boolean enabled,
		@DefaultValue("5s") Duration pollInterval,
		/** Chạy hết các job đang chờ rồi thoát (dùng khi thử tay và test), thay vì lặp mãi. */
		@DefaultValue("false") boolean runOnce,
		/** Worker giữ một job tối đa từng này thời gian; quá hạn thì worker khác được nhận lại. */
		@DefaultValue("10m") Duration lockDuration,
		@DefaultValue("3") int maxAttempts,
		@DefaultValue("classpath:db/migration/tenant") String tenantMigrationLocation) {
}
