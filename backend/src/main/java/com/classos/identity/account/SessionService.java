package com.classos.identity.account;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Base64;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.classos.common.auth.AuthenticatedUser;
import com.classos.identity.account.AuthProperties;

/**
 * Phiên đăng nhập lưu trong {@code platform.sessions}. Cookie chứa token ngẫu nhiên 256-bit;
 * DB chỉ lưu SHA-256 của token nên lộ DB không cho phép dùng lại phiên.
 */
@Service
@Profile("!migrate-platform")
public class SessionService {

	private static final int TOKEN_BYTES = 32;
	/** Token hợp lệ là Base64url không đệm của 32 byte = 43 ký tự; sai dạng thì khỏi hỏi DB. */
	private static final Pattern TOKEN_FORMAT = Pattern.compile("^[A-Za-z0-9_-]{43}$");
	private static final SecureRandom RANDOM = new SecureRandom();

	/** Kết quả tạo phiên: {@code token} chỉ tồn tại ở đây một lần để đặt vào cookie. */
	public record IssuedSession(String token, UUID sessionId) {
	}

	private final SessionMapper sessionMapper;
	private final AuthProperties properties;
	private final Clock clock;

	SessionService(SessionMapper sessionMapper, AuthProperties properties, Clock clock) {
		this.sessionMapper = sessionMapper;
		this.properties = properties;
		this.clock = clock;
	}

	@Transactional(transactionManager = "platformTransactionManager")
	public IssuedSession issue(UUID userId) {
		byte[] raw = new byte[TOKEN_BYTES];
		RANDOM.nextBytes(raw);
		String token = Base64.getUrlEncoder().withoutPadding().encodeToString(raw);

		OffsetDateTime now = OffsetDateTime.now(clock);
		OffsetDateTime absolute = now.plus(properties.sessionAbsoluteTimeout());
		UserSession session = new UserSession();
		session.setId(UUID.randomUUID());
		session.setUserId(userId);
		session.setTokenHash(hash(token));
		session.setCreatedAt(now);
		session.setLastSeenAt(now);
		session.setExpiresAt(earlier(now.plus(properties.sessionIdleTimeout()), absolute));
		session.setAbsoluteExpiresAt(absolute);
		sessionMapper.insert(session);
		return new IssuedSession(token, session.getId());
	}

	/** Trả người dùng nếu token thuộc một phiên còn hiệu lực; gia hạn trượt nhưng chỉ ghi DB mỗi {@code sessionTouchInterval}. */
	@Transactional(transactionManager = "platformTransactionManager")
	public Optional<AuthenticatedUser> authenticate(String token) {
		if (token == null || !TOKEN_FORMAT.matcher(token).matches()) {
			return Optional.empty();
		}
		OffsetDateTime now = OffsetDateTime.now(clock);
		Optional<UserSession> found = sessionMapper.findActiveByTokenHash(hash(token), now);
		found.ifPresent(session -> {
			Duration sinceLastSeen = Duration.between(session.getLastSeenAt(), now);
			if (sinceLastSeen.compareTo(properties.sessionTouchInterval()) >= 0) {
				sessionMapper.touch(session.getId(), now, now.plus(properties.sessionIdleTimeout()));
			}
		});
		return found.map(session -> new AuthenticatedUser(session.getUserId(), session.getId()));
	}

	/** Thu hồi mọi phiên khác của người dùng, giữ lại phiên hiện tại. */
	@Transactional(transactionManager = "platformTransactionManager")
	public int revokeOthers(UUID userId, UUID currentSessionId) {
		return sessionMapper.revokeOthers(userId, currentSessionId, OffsetDateTime.now(clock));
	}

	@Transactional(transactionManager = "platformTransactionManager")
	public void revoke(UUID sessionId) {
		sessionMapper.revoke(sessionId, OffsetDateTime.now(clock));
	}

	static byte[] hash(String token) {
		try {
			return MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
		}
		catch (NoSuchAlgorithmException ex) {
			throw new IllegalStateException("SHA-256 luôn có trong JDK", ex);
		}
	}

	private static OffsetDateTime earlier(OffsetDateTime a, OffsetDateTime b) {
		return a.isBefore(b) ? a : b;
	}

}
