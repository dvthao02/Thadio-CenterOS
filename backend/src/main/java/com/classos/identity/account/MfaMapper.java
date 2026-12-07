package com.classos.identity.account;

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** Truy vấn {@code platform.user_mfa} và {@code platform.user_mfa_recovery_codes}. SQL ở {@code mapper/platform/MfaMapper.xml}. */
@Mapper
public interface MfaMapper {

	Optional<UserMfa> findByUserId(@Param("userId") UUID userId);

	/** Tạo bản ghi mới; trả 0 dòng nếu đã có bản ghi. */
	int insertIfAbsent(@Param("userId") UUID userId, @Param("secretCipher") String secretCipher);

	/** Thay bí mật CHƯA xác nhận. Trả 0 dòng nếu đã có MFA đã xác nhận (không được ghi đè). */
	int replaceUnconfirmed(@Param("userId") UUID userId, @Param("secretCipher") String secretCipher);

	int confirm(@Param("userId") UUID userId, @Param("confirmedAt") OffsetDateTime confirmedAt, @Param("step") long step);

	/** Chỉ nhận bước lớn hơn bước đã dùng: trả 0 dòng nghĩa là mã này đã được dùng (replay). */
	int advanceStep(@Param("userId") UUID userId, @Param("step") long step);

	int deleteByUserId(@Param("userId") UUID userId);

	int deleteRecoveryCodes(@Param("userId") UUID userId);

	int insertRecoveryCode(@Param("userId") UUID userId, @Param("codeHash") byte[] codeHash);

	/** Đánh dấu dùng mã khôi phục; trả 0 dòng nếu không có mã đó hoặc đã dùng rồi. */
	int useRecoveryCode(@Param("userId") UUID userId, @Param("codeHash") byte[] codeHash, @Param("usedAt") OffsetDateTime usedAt);

	int countUnusedRecoveryCodes(@Param("userId") UUID userId);


}
