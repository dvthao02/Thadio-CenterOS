package com.classos.identity.account;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Cấu hình đăng nhập (tiền tố {@code classos.security}). Giá trị mặc định theo ADR-013:
 * cookie {@code Secure} bật sẵn (chạy HTTP ở local phải tắt tường minh), phiên hết hạn sau 30 ngày không dùng
 * và tối đa 90 ngày, khóa 15 phút sau 5 lần đăng nhập sai liên tiếp. MFA: xem {@code mfaSecretKey}, {@code requirePlatformMfa}.
 */
@ConfigurationProperties("classos.security")
public record AuthProperties(
		@DefaultValue("true") boolean cookieSecure,
		@DefaultValue("classos_session") String cookieName,
		@DefaultValue("30d") Duration sessionIdleTimeout,
		@DefaultValue("90d") Duration sessionAbsoluteTimeout,
		@DefaultValue("5m") Duration sessionTouchInterval,
		@DefaultValue("5") int maxFailedLogins,
		@DefaultValue("15m") Duration loginLockDuration,
		/** Khóa AES-256 (base64 của 32 byte) mã hóa bí mật TOTP trong DB. Để trống = tính năng MFA chưa bật trên máy chủ này. */
		@DefaultValue("") String mfaSecretKey,
		/** Bật thì quản trị platform phải có MFA mới gọi được API platform (đặt true trước production, AGENTS.md §8). */
		@DefaultValue("false") boolean requirePlatformMfa,
		/** Số lần gọi đăng nhập tối đa mỗi IP mỗi phút (0 = tắt). */
		@DefaultValue("30") int loginRateLimitPerMinute,
		/** Tin header X-Forwarded-For (chỉ bật khi API nằm sau reverse proxy của mình). */
		@DefaultValue("false") boolean trustForwardedFor,
		/** Thời hạn của link đặt mật khẩu dùng một lần. */
		@DefaultValue("24h") Duration passwordLinkLifetime) {
}
