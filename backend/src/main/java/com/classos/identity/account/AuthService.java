package com.classos.identity.account;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.classos.audit.AuditAction;
import com.classos.audit.AuditService;
import com.classos.common.auth.AuthenticatedUser;
import com.classos.common.error.ApiException;
import com.classos.common.error.ErrorCode;
import com.classos.identity.account.AuthProperties;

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
	private final AuthProperties properties;
	private final Clock clock;
	private final AuditService auditService;
	private final MfaService mfaService;
	private final PasswordLinkMapper passwordLinkMapper;
	/** Băm giả để so sánh khi không có tài khoản, giữ thời gian phản hồi gần như nhau. */
	private final String dummyHash;

	AuthService(UserMapper userMapper, CredentialMapper credentialMapper, SessionService sessionService,
			PasswordEncoder passwordEncoder, AuthProperties properties, Clock clock, AuditService auditService,
			MfaService mfaService, PasswordLinkMapper passwordLinkMapper) {
		this.userMapper = userMapper;
		this.credentialMapper = credentialMapper;
		this.sessionService = sessionService;
		this.passwordEncoder = passwordEncoder;
		this.properties = properties;
		this.clock = clock;
		this.auditService = auditService;
		this.mfaService = mfaService;
		this.passwordLinkMapper = passwordLinkMapper;
		this.dummyHash = passwordEncoder.encode("dummy-password-for-timing-only");
	}

	/**
	 * {@code noRollbackFor}: lần đăng nhập sai vẫn phải ghi bộ đếm/khóa dù ném lỗi.
	 */
	@Transactional(transactionManager = "platformTransactionManager", noRollbackFor = ApiException.class)
	public LoginResult login(String identifier, String password, String mfaCode) {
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
			auditService.recordAs(null, AuditAction.LOGIN_FAILED, user.getId(), "PASSWORD");
			countFailure(user.getId(), now);
			throw invalidCredentials();
		}

		// Mật khẩu đúng. Tài khoản bật MFA còn phải qua mã thứ hai; mã sai tính vào bộ đếm khóa như mật khẩu sai (6 chữ số dễ dò hơn mật khẩu).
		boolean hasMfa = mfaService.isEnabled(user.getId());
		if (hasMfa) {
			if (mfaCode == null || mfaCode.isBlank()) {
				throw new ApiException(ErrorCode.MFA_REQUIRED, "Nhập mã xác thực hai lớp để tiếp tục.");
			}
			if (!mfaService.verify(user.getId(), mfaCode)) {
				auditService.recordAs(null, AuditAction.LOGIN_FAILED, user.getId(), "MFA");
				countFailure(user.getId(), now);
				throw new ApiException(ErrorCode.INVALID_MFA_CODE, "Mã xác thực không đúng hoặc đã hết hạn.");
			}
		}
		if (credential.getFailedAttempts() > 0) {
			credentialMapper.resetFailures(user.getId());
		}
		if (passwordEncoder.upgradeEncoding(credential.getPasswordHash())) {
			credentialMapper.updatePasswordHash(user.getId(), passwordEncoder.encode(password), now);
		}
		auditService.recordAs(user.getId(), AuditAction.LOGIN_SUCCEEDED, user.getId(), hasMfa ? "MFA" : null);
		return new LoginResult(user, sessionService.issue(user.getId()));
	}

	/**
	 * Đổi mật khẩu của chính mình: phải đúng mật khẩu hiện tại (sai tính vào bộ đếm khóa như đăng nhập, vì phiên bị đánh cắp không được dùng để dò mật khẩu),
	 * mật khẩu mới theo {@link PasswordPolicy} và khác mật khẩu cũ. Thành công thì mọi phiên KHÁC bị thu hồi, phiên hiện tại giữ nguyên, ghi audit.
	 */
	@Transactional(transactionManager = "platformTransactionManager", noRollbackFor = ApiException.class)
	public void changePassword(AuthenticatedUser principal, String currentPassword, String newPassword) {
		OffsetDateTime now = OffsetDateTime.now(clock);
		Credential credential = credentialMapper.findByUserId(principal.userId())
				.orElseThrow(() -> new ApiException(ErrorCode.UNAUTHENTICATED, "Vui lòng đăng nhập."));
		if (credential.getLockedUntil() != null && credential.getLockedUntil().isAfter(now)) {
			matches(currentPassword, dummyHash);
			throw wrongCurrentPassword();
		}
		if (!matches(currentPassword, credential.getPasswordHash())) {
			countFailure(principal.userId(), now);
			throw wrongCurrentPassword();
		}
		PasswordPolicy.validate(newPassword);
		if (newPassword.equals(currentPassword)) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "Mật khẩu mới phải khác mật khẩu hiện tại.");
		}
		credentialMapper.updatePasswordHash(principal.userId(), passwordEncoder.encode(newPassword), now);
		credentialMapper.resetFailures(principal.userId());
		sessionService.revokeOthers(principal.userId(), principal.sessionId());
		passwordLinkMapper.revokeOpen(principal.userId(), now);
		auditService.record(AuditAction.PASSWORD_CHANGED, principal.userId(), null, null, null, null);
	}

	/** Đếm một lần sai; đúng lần chạm ngưỡng thì ghi thêm sự kiện khóa tạm (UPDATE giữ khóa dòng nên chỉ một bên thấy đúng ngưỡng). */
	private void countFailure(UUID userId, OffsetDateTime now) {
		credentialMapper.recordFailure(userId, properties.maxFailedLogins(), now.plus(properties.loginLockDuration()));
		if (credentialMapper.findByUserId(userId).orElseThrow().getFailedAttempts() == properties.maxFailedLogins()) {
			auditService.recordAs(null, AuditAction.LOGIN_LOCKED, userId, null);
		}
	}

	private static ApiException wrongCurrentPassword() {
		return new ApiException(ErrorCode.REQUEST_REJECTED, "Mật khẩu hiện tại không đúng.");
	}

	/**
	 * Tắt MFA của chính mình: phải đúng mật khẩu VÀ một mã MFA hợp lệ (phiên bị đánh cắp không đủ để gỡ lớp bảo vệ thứ hai).
	 * Sai tính vào bộ đếm khóa. Các phiên khác bị thu hồi.
	 */
	@Transactional(transactionManager = "platformTransactionManager", noRollbackFor = ApiException.class)
	public void disableMfa(AuthenticatedUser principal, String password, String mfaCode) {
		OffsetDateTime now = OffsetDateTime.now(clock);
		Credential credential = credentialMapper.findByUserId(principal.userId())
				.orElseThrow(() -> new ApiException(ErrorCode.UNAUTHENTICATED, "Vui lòng đăng nhập."));
		if (credential.getLockedUntil() != null && credential.getLockedUntil().isAfter(now)) {
			matches(password, dummyHash);
			throw wrongCurrentPassword();
		}
		if (!matches(password, credential.getPasswordHash())) {
			countFailure(principal.userId(), now);
			throw wrongCurrentPassword();
		}
		if (!mfaService.verify(principal.userId(), mfaCode)) {
			countFailure(principal.userId(), now);
			throw new ApiException(ErrorCode.INVALID_MFA_CODE, "Mã xác thực không đúng hoặc đã hết hạn.");
		}
		mfaService.disable(principal.userId());
		sessionService.revokeOthers(principal.userId(), principal.sessionId());
	}

	/**
	 * Xác nhận lại danh tính trước thao tác nhạy cảm (trao quyền cho người khác): mật khẩu và, nếu đã bật, mã xác thực hai lớp.
	 * Phiên bị đánh cắp không đủ để làm. Sai tính vào bộ đếm khóa như đăng nhập. Gọi NGOÀI transaction nghiệp vụ để bộ đếm không bị rollback.
	 */
	@Transactional(transactionManager = "platformTransactionManager", noRollbackFor = ApiException.class)
	public void confirmIdentity(AuthenticatedUser principal, String password, String mfaCode) {
		OffsetDateTime now = OffsetDateTime.now(clock);
		Credential credential = credentialMapper.findByUserId(principal.userId())
				.orElseThrow(() -> new ApiException(ErrorCode.UNAUTHENTICATED, "Vui lòng đăng nhập."));
		if (credential.getLockedUntil() != null && credential.getLockedUntil().isAfter(now)) {
			matches(password, dummyHash);
			throw wrongCurrentPassword();
		}
		if (!matches(password, credential.getPasswordHash())) {
			countFailure(principal.userId(), now);
			throw wrongCurrentPassword();
		}
		if (mfaService.isEnabled(principal.userId()) && !mfaService.verify(principal.userId(), mfaCode)) {
			countFailure(principal.userId(), now);
			// 400 chứ không phải 401: phiên vẫn hợp lệ, chỉ thao tác này bị từ chối.
			throw new ApiException(ErrorCode.REQUEST_REJECTED, "Mã xác thực hai lớp không đúng hoặc còn thiếu.");
		}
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
