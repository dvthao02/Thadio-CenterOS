package com.classos.identity.account;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.classos.audit.AuditAction;
import com.classos.audit.AuditService;
import com.classos.common.error.ApiException;
import com.classos.common.error.ErrorCode;

/**
 * Xác thực hai lớp TOTP: đăng ký (enroll) → xác nhận bằng một mã hợp lệ (confirm, trả mã khôi phục một lần) → mọi lần đăng nhập sau đó
 * phải kèm mã. Mã TOTP chỉ dùng được một lần (chặn replay); mã khôi phục dùng được một lần rồi mất hiệu lực.
 */
@Service
@Profile("!migrate-platform")
public class MfaService {

	public record Enrollment(String secret, String otpauthUri) {
	}

	private static final int RECOVERY_CODE_COUNT = 8;
	private static final String RECOVERY_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
	private static final SecureRandom RANDOM = new SecureRandom();
	private static final String ISSUER = "ClassOS";

	private final MfaMapper mfaMapper;
	private final UserMapper userMapper;
	private final Clock clock;
	private final AuditService auditService;
	/** Null khi chưa cấu hình khóa: các thao tác cần bí mật trả lỗi rõ ràng thay vì chạy với khóa mặc định không an toàn. */
	private final MfaSecretCipher cipher;

	MfaService(MfaMapper mfaMapper, UserMapper userMapper, Clock clock, AuditService auditService, AuthProperties properties) {
		this.mfaMapper = mfaMapper;
		this.userMapper = userMapper;
		this.clock = clock;
		this.auditService = auditService;
		boolean hasKey = properties.mfaSecretKey() != null && !properties.mfaSecretKey().isBlank();
		if (properties.requirePlatformMfa() && !hasKey) {
			// Bắt buộc MFA mà không có khóa mã hóa thì không ai đăng ký được: dừng khởi động còn hơn khóa cả quản trị.
			throw new IllegalStateException("classos.security.require-platform-mfa=true cần classos.security.mfa-secret-key");
		}
		this.cipher = hasKey ? new MfaSecretCipher(properties.mfaSecretKey()) : null;
	}

	@Transactional(readOnly = true, transactionManager = "platformTransactionManager")
	public boolean isEnabled(UUID userId) {
		return mfaMapper.findByUserId(userId).map(UserMfa::isConfirmed).orElse(false);
	}

	@Transactional(readOnly = true, transactionManager = "platformTransactionManager")
	public int recoveryCodesLeft(UUID userId) {
		return mfaMapper.countUnusedRecoveryCodes(userId);
	}

	/** Sinh bí mật mới (chưa có hiệu lực cho đến khi confirm). Gọi lại khi chưa confirm sẽ thay bí mật cũ. */
	@Transactional(transactionManager = "platformTransactionManager")
	public Enrollment enroll(UUID userId, String accountLabel) {
		requireConfigured();
		String secret = Totp.newSecret();
		String stored = cipher.encrypt(userId, secret);
		if (mfaMapper.insertIfAbsent(userId, stored) == 0 && mfaMapper.replaceUnconfirmed(userId, stored) == 0) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Xác thực hai lớp đã được bật. Hãy tắt trước khi đăng ký lại.");
		}
		String label = java.net.URLEncoder.encode(ISSUER + ":" + accountLabel, StandardCharsets.UTF_8).replace("+", "%20");
		String uri = "otpauth://totp/" + label + "?secret=" + secret + "&issuer=" + ISSUER + "&algorithm=SHA1&digits=6&period=30";
		return new Enrollment(secret, uri);
	}

	/** Xác nhận bằng mã đầu tiên từ ứng dụng; trả các mã khôi phục (chỉ hiển thị đúng một lần). */
	@Transactional(transactionManager = "platformTransactionManager")
	public List<String> confirm(UUID userId, String code) {
		requireConfigured();
		UserMfa mfa = mfaMapper.findByUserId(userId)
				.orElseThrow(() -> new ApiException(ErrorCode.REQUEST_REJECTED, "Chưa đăng ký xác thực hai lớp."));
		if (mfa.isConfirmed()) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Xác thực hai lớp đã được bật.");
		}
		long step = Totp.match(cipher.decrypt(userId, mfa.getSecretCipher()), code, Totp.stepAt(clock.instant().getEpochSecond()));
		if (step < 0) {
			throw new ApiException(ErrorCode.INVALID_MFA_CODE, "Mã xác thực không đúng hoặc đã hết hạn.");
		}
		mfaMapper.confirm(userId, OffsetDateTime.now(clock), step);
		mfaMapper.deleteRecoveryCodes(userId);
		List<String> codes = new ArrayList<>(RECOVERY_CODE_COUNT);
		for (int i = 0; i < RECOVERY_CODE_COUNT; i++) {
			String recovery = newRecoveryCode();
			mfaMapper.insertRecoveryCode(userId, hash(normalizeRecovery(recovery)));
			codes.add(recovery);
		}
		auditService.record(AuditAction.MFA_ENABLED, userId, null, null, null, null);
		return codes;
	}

	/**
	 * Kiểm mã khi đăng nhập hoặc trước thao tác nhạy cảm: 6 chữ số = TOTP (mỗi mã một lần), khác = mã khôi phục (mỗi mã một lần).
	 * Trả false nếu sai; không ném lỗi để người gọi tự quyết (tăng bộ đếm khóa).
	 */
	@Transactional(transactionManager = "platformTransactionManager")
	public boolean verify(UUID userId, String code) {
		UserMfa mfa = mfaMapper.findByUserId(userId).filter(UserMfa::isConfirmed).orElse(null);
		if (mfa == null || code == null || code.isBlank()) {
			return false;
		}
		String trimmed = code.trim();
		if (trimmed.matches("[0-9]{" + Totp.DIGITS + "}")) {
			requireConfigured();
			long step = Totp.match(cipher.decrypt(userId, mfa.getSecretCipher()), trimmed, Totp.stepAt(clock.instant().getEpochSecond()));
			return step >= 0 && mfaMapper.advanceStep(userId, step) == 1;
		}
		String normalized = normalizeRecovery(trimmed);
		return normalized.length() == 10 && mfaMapper.useRecoveryCode(userId, hash(normalized), OffsetDateTime.now(clock)) == 1;
	}

	@Transactional(transactionManager = "platformTransactionManager")
	public void disable(UUID userId) {
		mfaMapper.deleteRecoveryCodes(userId);
		if (mfaMapper.deleteByUserId(userId) > 0) {
			auditService.record(AuditAction.MFA_DISABLED, userId, null, null, null, null);
		}
	}

	/** Nhãn hiển thị trong ứng dụng xác thực: email, hoặc số điện thoại nếu không có email. */
	public String accountLabel(UUID userId) {
		return userMapper.findById(userId)
				.map(user -> user.getEmail() != null ? user.getEmail() : user.getPhoneE164())
				.orElse("user");
	}

	private void requireConfigured() {
		if (cipher == null) {
			throw new ApiException(ErrorCode.INTERNAL_ERROR, "Xác thực hai lớp chưa được cấu hình trên máy chủ.");
		}
	}

	private static String newRecoveryCode() {
		StringBuilder sb = new StringBuilder(11);
		for (int i = 0; i < 10; i++) {
			if (i == 5) {
				sb.append('-');
			}
			sb.append(RECOVERY_ALPHABET.charAt(RANDOM.nextInt(RECOVERY_ALPHABET.length())));
		}
		return sb.toString();
	}

	private static String normalizeRecovery(String code) {
		return code.toUpperCase(Locale.ROOT).replaceAll("[^A-Z2-7]", "");
	}

	private static byte[] hash(String normalized) {
		try {
			return MessageDigest.getInstance("SHA-256").digest(normalized.getBytes(StandardCharsets.UTF_8));
		}
		catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		}
	}

}
