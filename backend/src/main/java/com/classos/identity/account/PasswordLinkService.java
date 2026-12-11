package com.classos.identity.account;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Base64;
import java.util.UUID;
import java.util.regex.Pattern;

import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.classos.audit.AuditAction;
import com.classos.audit.AuditService;
import com.classos.common.error.ApiException;
import com.classos.common.error.ErrorCode;

/**
 * Link dùng một lần để đặt mật khẩu mới. Người cấp chỉ thấy token đúng một lần; DB lưu SHA-256.
 * Dùng link không tắt MFA: tài khoản đã bật MFA vẫn phải nhập mã khi đăng nhập.
 * Ai được cấp link cho ai là việc của nơi gọi {@link #issue}; link do trung tâm cấp đi qua {@link #issueForCenter}.
 */
@Service
@Profile("!migrate-platform")
public class PasswordLinkService {

	private static final int TOKEN_BYTES = 32;
	private static final Pattern TOKEN_FORMAT = Pattern.compile("^[A-Za-z0-9_-]{43}$");
	private static final SecureRandom RANDOM = new SecureRandom();

	public record IssuedLink(String token, OffsetDateTime expiresAt) {
		@Override
		public String toString() {
			return "IssuedLink[token=***, expiresAt=" + expiresAt + "]";
		}
	}

	/** Nhóm tài khoản mà trung tâm đặt lại mật khẩu cho: nhân sự (do chủ sở hữu) hoặc phụ huynh. */
	public enum CenterAudience {
		STAFF("Không cấp lại được từ trung tâm: tài khoản là chủ sở hữu, còn được dùng ở nơi khác hoặc đã ngừng hoạt động. Hãy liên hệ ClassOS."),
		GUARDIAN("Không cấp lại được tại đây: tài khoản còn là nhân sự, còn được dùng ở nơi khác hoặc đã ngừng hoạt động. "
				+ "Nhân sự thì chủ trung tâm cấp lại ở trang Nhân sự; trường hợp khác hãy liên hệ ClassOS.");

		private final String refusal;

		CenterAudience(String refusal) {
			this.refusal = refusal;
		}
	}

	private final PasswordLinkMapper linkMapper;
	private final CredentialMapper credentialMapper;
	private final SessionMapper sessionMapper;
	private final PasswordEncoder passwordEncoder;
	private final AuthProperties properties;
	private final AuditService auditService;
	private final Clock clock;

	PasswordLinkService(PasswordLinkMapper linkMapper, CredentialMapper credentialMapper, SessionMapper sessionMapper,
			PasswordEncoder passwordEncoder, AuthProperties properties, AuditService auditService, Clock clock) {
		this.linkMapper = linkMapper;
		this.credentialMapper = credentialMapper;
		this.sessionMapper = sessionMapper;
		this.passwordEncoder = passwordEncoder;
		this.properties = properties;
		this.auditService = auditService;
		this.clock = clock;
	}

	/** Cấp link mới và thu hồi link đang mở của tài khoản đó. */
	@Transactional(transactionManager = "platformTransactionManager")
	public IssuedLink issue(UUID userId, UUID createdBy) {
		return create(userId, createdBy, null, null);
	}

	/** Trung tâm cấp link cho thành viên của mình. Nơi gọi đã kiểm quyền và bắt người cấp nhập lại mật khẩu. */
	@Transactional(transactionManager = "platformTransactionManager")
	public IssuedLink issueForCenter(UUID tenantId, UUID userId, UUID createdBy, CenterAudience audience) {
		if (userId.equals(createdBy)) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Mật khẩu của chính bạn thì đổi ở trang Bảo mật tài khoản.");
		}
		if (!linkMapper.centerMayReset(userId, tenantId, audience.name())) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT, audience.refusal);
		}
		return create(userId, createdBy, tenantId, audience.name());
	}

	private IssuedLink create(UUID userId, UUID createdBy, UUID tenantId, String audience) {
		byte[] raw = new byte[TOKEN_BYTES];
		RANDOM.nextBytes(raw);
		String token = Base64.getUrlEncoder().withoutPadding().encodeToString(raw);
		OffsetDateTime now = OffsetDateTime.now(clock);
		OffsetDateTime expiresAt = now.plus(properties.passwordLinkLifetime());
		linkMapper.revokeOpen(userId, now);
		linkMapper.insert(userId, SessionService.hash(token), expiresAt, createdBy, tenantId, audience);
		auditService.record(AuditAction.PASSWORD_LINK_ISSUED, userId, tenantId, null, null, null);
		return new IssuedLink(token, expiresAt);
	}

	/**
	 * Đổi mật khẩu bằng link: thu hồi mọi phiên và xóa trạng thái khóa đăng nhập.
	 * Mật khẩu không đạt thì link vẫn dùng được để nhập lại.
	 */
	@Transactional(transactionManager = "platformTransactionManager")
	public void redeem(String token, String newPassword) {
		OffsetDateTime now = OffsetDateTime.now(clock);
		if (token == null || !TOKEN_FORMAT.matcher(token).matches()) {
			throw invalidLink();
		}
		PasswordLink link = linkMapper.findRedeemable(SessionService.hash(token), now).orElseThrow(PasswordLinkService::invalidLink);
		PasswordPolicy.validate(newPassword);
		if (linkMapper.markUsed(link.getId(), now) != 1) {
			throw invalidLink();
		}
		credentialMapper.updatePasswordHash(link.getUserId(), passwordEncoder.encode(newPassword), now);
		credentialMapper.resetFailures(link.getUserId());
		sessionMapper.revokeAll(link.getUserId(), now);
		auditService.record(AuditAction.PASSWORD_RESET_BY_LINK, link.getUserId(), null, null, null, null);
	}

	private static ApiException invalidLink() {
		return new ApiException(ErrorCode.PASSWORD_LINK_INVALID, "Link đã dùng, đã hết hạn hoặc không đúng. Hãy xin link mới.");
	}

}
