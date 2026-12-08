package com.classos.identity.account;

import java.util.UUID;

import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.classos.common.error.ApiException;
import com.classos.common.error.ErrorCode;
import com.classos.audit.AuditAction;
import com.classos.audit.AuditService;

@Service
@Profile("!migrate-platform")
public class UserService {

	private static final int DISPLAY_NAME_MAX = 100;

	private final UserMapper userMapper;
	private final CredentialMapper credentialMapper;
	private final PasswordEncoder passwordEncoder;
	private final AuditService auditService;

	UserService(UserMapper userMapper, CredentialMapper credentialMapper, PasswordEncoder passwordEncoder,
			AuditService auditService) {
		this.userMapper = userMapper;
		this.credentialMapper = credentialMapper;
		this.passwordEncoder = passwordEncoder;
		this.auditService = auditService;
	}

	/**
	 * Tạo tài khoản ACTIVE với mật khẩu đã băm. Cần ít nhất email hoặc số điện thoại. Trùng định danh
	 * ném {@code DuplicateKeyException} (API trả 409). Chưa có đăng ký công khai: chỉ luồng onboarding có kiểm soát
	 * hoặc profile {@code create-user} gọi hàm này.
	 */
	@Transactional(transactionManager = "platformTransactionManager")
	public User createUser(String email, String phone, String displayName, String rawPassword) {
		String normalizedEmail = null;
		if (email != null && !email.isBlank()) {
			normalizedEmail = IdentifierNormalizer.email(email)
					.orElseThrow(() -> new ApiException(ErrorCode.VALIDATION_FAILED, "Email không hợp lệ."));
		}
		String normalizedPhone = null;
		if (phone != null && !phone.isBlank()) {
			normalizedPhone = IdentifierNormalizer.phone(phone)
					.orElseThrow(() -> new ApiException(ErrorCode.VALIDATION_FAILED, "Số điện thoại không hợp lệ."));
		}
		if (normalizedEmail == null && normalizedPhone == null) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "Cần ít nhất email hoặc số điện thoại.");
		}
		String name = displayName == null ? "" : displayName.trim();
		if (name.isEmpty() || name.length() > DISPLAY_NAME_MAX) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED,
					"Tên hiển thị phải từ 1 đến " + DISPLAY_NAME_MAX + " ký tự.");
		}
		PasswordPolicy.validate(rawPassword);

		User user = new User();
		user.setId(UUID.randomUUID());
		user.setEmail(normalizedEmail);
		user.setPhoneE164(normalizedPhone);
		user.setDisplayName(name);
		user.setStatus(UserStatus.ACTIVE);
		userMapper.insert(user);
		credentialMapper.insert(user.getId(), passwordEncoder.encode(rawPassword));
		return userMapper.findById(user.getId()).orElseThrow();
	}

	/**
	 * Tạo tài khoản cho người chưa tự đặt mật khẩu: mật khẩu ngẫu nhiên, không trả ra, không ai biết.
	 * Chủ tài khoản đặt mật khẩu bằng link một lần ({@link PasswordLinkService}).
	 */
	@Transactional(transactionManager = "platformTransactionManager")
	public User createAwaitingPassword(String identifier, String displayName) {
		byte[] secret = new byte[32];
		new java.security.SecureRandom().nextBytes(secret);
		boolean isEmail = IdentifierNormalizer.looksLikeEmail(identifier);
		return createUser(isEmail ? identifier : null, isEmail ? null : identifier, displayName,
				java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(secret));
	}

	/** Tìm tài khoản ACTIVE theo email hoặc số điện thoại (cùng quy tắc chuẩn hóa với đăng nhập). */
	@Transactional(readOnly = true, transactionManager = "platformTransactionManager")
	public java.util.Optional<User> findActiveByIdentifier(String identifier) {
		java.util.Optional<User> found = IdentifierNormalizer.looksLikeEmail(identifier)
				? IdentifierNormalizer.email(identifier).flatMap(userMapper::findByEmail)
				: IdentifierNormalizer.phone(identifier).flatMap(userMapper::findByPhone);
		return found.filter(user -> user.getStatus() == UserStatus.ACTIVE);
	}

	/**
	 * Cấp role PLATFORM_ADMIN cho một tài khoản: từ dòng lệnh có cờ cho phép, hoặc từ màn quản trị sau khi người cấp xác nhận lại mật khẩu.
	 * Ghi audit; cấp lần hai là no-op và không ghi audit thừa.
	 */
	@Transactional(transactionManager = "platformTransactionManager")
	public boolean grantPlatformAdmin(UUID userId) {
		userMapper.findById(userId)
				.orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy người dùng."));
		boolean granted = userMapper.insertPlatformRole(userId, "PLATFORM_ADMIN") > 0;
		if (granted) {
			userMapper.deleteStaffRoles(userId);
			auditService.record(AuditAction.PLATFORM_ADMIN_GRANTED, userId, null, null, "PLATFORM_ADMIN", null);
		}
		return granted;
	}

	/** Gỡ mọi role platform. Người gọi chịu trách nhiệm giữ lại ít nhất một quản trị. */
	@Transactional(transactionManager = "platformTransactionManager")
	public boolean revokePlatformAdmin(UUID userId) {
		boolean revoked = userMapper.deletePlatformRoles(userId) > 0;
		if (revoked) {
			auditService.record(AuditAction.PLATFORM_ADMIN_REVOKED, userId, null, "PLATFORM_ADMIN", null, null);
		}
		return revoked;
	}

	@Transactional(readOnly = true, transactionManager = "platformTransactionManager")
	public boolean isActive(UUID id) {
		return userMapper.findById(id).filter(user -> user.getStatus() == UserStatus.ACTIVE).isPresent();
	}

	@Transactional(readOnly = true, transactionManager = "platformTransactionManager")
	public User getActiveUser(UUID id) {
		return userMapper.findById(id)
				.filter(user -> user.getStatus() == UserStatus.ACTIVE)
				.orElseThrow(() -> new ApiException(ErrorCode.UNAUTHENTICATED, "Vui lòng đăng nhập."));
	}

}
