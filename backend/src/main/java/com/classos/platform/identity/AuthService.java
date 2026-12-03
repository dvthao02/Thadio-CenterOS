package com.classos.platform.identity;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Optional;

import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.classos.common.auth.AuthenticatedUser;
import com.classos.common.error.ApiException;
import com.classos.common.error.ErrorCode;
import com.classos.security.SecurityProperties;

/**
 * Đăng nhập, đăng xuất. Mọi lý do đăng nhập thất bại (không có tài khoản, sai mật khẩu, đang bị khóa, tài khoản bị vô hiệu)
 * trả cùng một lỗi {@code INVALID_CREDENTIALS} và đều tốn thời gian băm tương đương, để không dò được tài khoản nào tồn tại.
 */
@Service
@Profile("!migrate-platform")
public class AuthService {

	public record LoginResult(User user, SessionService.IssuedSession session) {
	}

	private final UserMapper userMapper;
	private final CredentialMapper credentialMapper;
	private final SessionService sessionService;
	private final PasswordEncoder passwordEncoder;
	private final SecurityProperties properties;
	private final Clock clock;
	/** Băm giả để so sánh khi không có tài khoản, giữ thời gian phản hồi gần như nhau. */
	private final String dummyHash;

	AuthService(UserMapper userMapper, CredentialMapper credentialMapper, SessionService sessionService,
			PasswordEncoder passwordEncoder, SecurityProperties properties, Clock clock) {
		this.userMapper = userMapper;
		this.credentialMapper = credentialMapper;
		this.sessionService = sessionService;
		this.passwordEncoder = passwordEncoder;
		this.properties = properties;
		this.clock = clock;
		this.dummyHash = passwordEncoder.encode("dummy-password-for-timing-only");
	}

	/**
	 * {@code noRollbackFor}: lần đăng nhập sai vẫn phải ghi bộ đếm/khóa dù ném lỗi.
	 */
	@Transactional(transactionManager = "platformTransactionManager", noRollbackFor = ApiException.class)
	public LoginResult login(String identifier, String password) {
		OffsetDateTime now = OffsetDateTime.now(clock);

		User user = findByIdentifier(identifier)
				.filter(candidate -> candidate.getStatus() == UserStatus.ACTIVE)
				.orElse(null);
		Credential credential = user == null ? null : credentialMapper.findByUserId(user.getId()).orElse(null);
		if (credential == null) {
			matches(password, dummyHash);
			throw invalidCredentials();
		}

		if (credential.getLockedUntil() != null) {
			if (credential.getLockedUntil().isAfter(now)) {
				// Đang khóa: mật khẩu đúng cũng bị từ chối, và không tăng bộ đếm.
				matches(password, dummyHash);
				throw invalidCredentials();
			}
			// Hết thời gian khóa: bắt đầu đếm lại từ 0.
			credentialMapper.resetFailures(user.getId());
			credential.setFailedAttempts(0);
		}

		if (!matches(password, credential.getPasswordHash())) {
			credentialMapper.recordFailure(user.getId(), properties.maxFailedLogins(),
					now.plus(properties.loginLockDuration()));
			throw invalidCredentials();
		}

		if (credential.getFailedAttempts() > 0) {
			credentialMapper.resetFailures(user.getId());
		}
		if (passwordEncoder.upgradeEncoding(credential.getPasswordHash())) {
			credentialMapper.updatePasswordHash(user.getId(), passwordEncoder.encode(password), now);
		}
		return new LoginResult(user, sessionService.issue(user.getId()));
	}

	public void logout(AuthenticatedUser principal) {
		sessionService.revoke(principal.sessionId());
	}

	private Optional<User> findByIdentifier(String identifier) {
		if (IdentifierNormalizer.looksLikeEmail(identifier)) {
			return IdentifierNormalizer.email(identifier).flatMap(userMapper::findByEmail);
		}
		return IdentifierNormalizer.phone(identifier).flatMap(userMapper::findByPhone);
	}

	/** Mật khẩu dài hơn giới hạn bcrypt không thể đúng; vẫn băm một chuỗi rỗng để tốn thời gian như bình thường. */
	private boolean matches(String rawPassword, String hash) {
		boolean tooLong = PasswordPolicy.exceedsMaxBytes(rawPassword);
		boolean result = passwordEncoder.matches(tooLong ? "" : rawPassword, hash);
		return result && !tooLong;
	}

	private static ApiException invalidCredentials() {
		return new ApiException(ErrorCode.INVALID_CREDENTIALS, "Thông tin đăng nhập không đúng.");
	}

}
