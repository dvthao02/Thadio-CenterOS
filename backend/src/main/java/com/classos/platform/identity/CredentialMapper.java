package com.classos.platform.identity;

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** Truy vấn {@code platform.credentials}. SQL nằm ở {@code mapper/platform/CredentialMapper.xml}. */
@Mapper
public interface CredentialMapper {

	Optional<Credential> findByUserId(@Param("userId") UUID userId);

	int insert(@Param("userId") UUID userId, @Param("passwordHash") String passwordHash);

	/** Tăng bộ đếm sai trong một câu lệnh nguyên tử; đạt ngưỡng thì khóa đến {@code lockedUntil}. */
	int recordFailure(@Param("userId") UUID userId, @Param("maxAttempts") int maxAttempts,
			@Param("lockedUntil") OffsetDateTime lockedUntil);

	int resetFailures(@Param("userId") UUID userId);

	int updatePasswordHash(@Param("userId") UUID userId, @Param("passwordHash") String passwordHash,
			@Param("changedAt") OffsetDateTime changedAt);

}
