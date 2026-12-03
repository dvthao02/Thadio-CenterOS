package com.classos.identity.account;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Cấu hình đăng nhập (tiền tố {@code classos.security}). Giá trị mặc định theo ADR-013:
 * cookie {@code Secure} bật sẵn (chạy HTTP ở local phải tắt tường minh), phiên hết hạn sau 30 ngày không dùng
 * và tối đa 90 ngày, khóa 15 phút sau 5 lần đăng nhập sai liên tiếp.
 */
@ConfigurationProperties("classos.security")
public record AuthProperties(
		@DefaultValue("true") boolean cookieSecure,
		@DefaultValue("classos_session") String cookieName,
		@DefaultValue("30d") Duration sessionIdleTimeout,
		@DefaultValue("90d") Duration sessionAbsoluteTimeout,
		@DefaultValue("5m") Duration sessionTouchInterval,
		@DefaultValue("5") int maxFailedLogins,
		@DefaultValue("15m") Duration loginLockDuration) {
}
