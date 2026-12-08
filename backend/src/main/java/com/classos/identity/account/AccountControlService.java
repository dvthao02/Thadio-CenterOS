package com.classos.identity.account;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.classos.audit.AuditAction;
import com.classos.audit.AuditService;
import com.classos.audit.ReasonCode;

/**
 * Thao tác quản trị trên tài khoản người khác, mỗi thao tác kèm audit trong cùng transaction.
 * Ai được làm với ai là việc của nơi gọi.
 */
@Service
@Profile("!migrate-platform")
public class AccountControlService {

	private final UserMapper userMapper;
	private final SessionMapper sessionMapper;
	private final PasswordLinkMapper linkMapper;
	private final MfaMapper mfaMapper;
	private final AuditService auditService;
	private final Clock clock;

	AccountControlService(UserMapper userMapper, SessionMapper sessionMapper, PasswordLinkMapper linkMapper,
			MfaMapper mfaMapper, AuditService auditService, Clock clock) {
		this.userMapper = userMapper;
		this.sessionMapper = sessionMapper;
		this.linkMapper = linkMapper;
		this.mfaMapper = mfaMapper;
		this.auditService = auditService;
		this.clock = clock;
	}

	/** Khóa dòng các quản trị đang hoạt động đến hết transaction, để hai người không khóa lẫn nhau cùng lúc. */
	@Transactional(transactionManager = "platformTransactionManager")
	public List<UUID> lockActivePlatformAdmins() {
		return userMapper.lockActivePlatformAdmins();
	}

	/** Khóa tài khoản: mất mọi phiên và link đặt mật khẩu đang mở. Trả {@code false} nếu không ở trạng thái ACTIVE. */
	@Transactional(transactionManager = "platformTransactionManager")
	public boolean disable(UUID userId, ReasonCode reason) {
		OffsetDateTime now = OffsetDateTime.now(clock);
		if (userMapper.updateStatus(userId, UserStatus.ACTIVE, UserStatus.DISABLED, now) == 0) {
			return false;
		}
		sessionMapper.revokeAll(userId, now);
		linkMapper.revokeOpen(userId, now);
		auditService.record(AuditAction.USER_DISABLED, userId, null, UserStatus.ACTIVE.name(), UserStatus.DISABLED.name(), reason);
		return true;
	}

	/** Mở lại. Phiên cũ không sống lại. Trả {@code false} nếu không ở trạng thái DISABLED. */
	@Transactional(transactionManager = "platformTransactionManager")
	public boolean enable(UUID userId, ReasonCode reason) {
		if (userMapper.updateStatus(userId, UserStatus.DISABLED, UserStatus.ACTIVE, OffsetDateTime.now(clock)) == 0) {
			return false;
		}
		auditService.record(AuditAction.USER_ENABLED, userId, null, UserStatus.DISABLED.name(), UserStatus.ACTIVE.name(), reason);
		return true;
	}

	@Transactional(transactionManager = "platformTransactionManager")
	public void revokeSessions(UUID userId, ReasonCode reason) {
		sessionMapper.revokeAll(userId, OffsetDateTime.now(clock));
		auditService.record(AuditAction.SESSIONS_REVOKED, userId, null, null, null, reason);
	}

	/** Gỡ xác thực hai lớp (mất thiết bị và mã khôi phục) và đăng xuất mọi nơi. Trả {@code false} nếu chưa từng đăng ký. */
	@Transactional(transactionManager = "platformTransactionManager")
	public boolean resetMfa(UUID userId, ReasonCode reason) {
		mfaMapper.deleteRecoveryCodes(userId);
		if (mfaMapper.deleteByUserId(userId) == 0) {
			return false;
		}
		sessionMapper.revokeAll(userId, OffsetDateTime.now(clock));
		auditService.record(AuditAction.MFA_RESET, userId, null, null, null, reason);
		return true;
	}

}
