package com.classos.identity.account;

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** Truy vấn {@code platform.sessions}. SQL nằm ở {@code mapper/platform/SessionMapper.xml}. */
@Mapper
public interface SessionMapper {

	int insert(UserSession session);

	/** Chỉ trả phiên còn hiệu lực (chưa thu hồi, chưa hết hạn cả hai loại) của người dùng ACTIVE. */
	Optional<UserSession> findActiveByTokenHash(@Param("tokenHash") byte[] tokenHash, @Param("now") OffsetDateTime now);

	int touch(@Param("id") UUID id, @Param("lastSeenAt") OffsetDateTime lastSeenAt,
			@Param("expiresAt") OffsetDateTime expiresAt);

	int revoke(@Param("id") UUID id, @Param("revokedAt") OffsetDateTime revokedAt);

	/** Thu hồi mọi phiên còn hiệu lực của người dùng trừ phiên hiện tại (sau khi đổi mật khẩu). */
	int revokeOthers(@Param("userId") UUID userId, @Param("exceptId") UUID exceptId, @Param("revokedAt") OffsetDateTime revokedAt);

	/** Thu hồi mọi phiên của người dùng (sau khi đặt lại mật khẩu bằng link). */
	int revokeAll(@Param("userId") UUID userId, @Param("revokedAt") OffsetDateTime revokedAt);

}
