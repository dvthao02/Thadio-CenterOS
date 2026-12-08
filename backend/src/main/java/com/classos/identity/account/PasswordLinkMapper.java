package com.classos.identity.account;

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** Truy vấn {@code platform.password_links}. SQL nằm ở {@code mapper/platform/PasswordLinkMapper.xml}. */
@Mapper
public interface PasswordLinkMapper {

	int insert(@Param("userId") UUID userId, @Param("tokenHash") byte[] tokenHash,
			@Param("expiresAt") OffsetDateTime expiresAt, @Param("createdBy") UUID createdBy);

	/** Link chưa dùng, chưa thu hồi, chưa hết hạn, của tài khoản đang ACTIVE. */
	Optional<PasswordLink> findRedeemable(@Param("tokenHash") byte[] tokenHash, @Param("now") OffsetDateTime now);

	/** Trả 0 nếu link vừa bị dùng hoặc thu hồi bởi yêu cầu khác. */
	int markUsed(@Param("id") UUID id, @Param("usedAt") OffsetDateTime usedAt);

	int revokeOpen(@Param("userId") UUID userId, @Param("revokedAt") OffsetDateTime revokedAt);

}
