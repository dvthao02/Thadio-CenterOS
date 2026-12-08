package com.classos.identity.account;

import java.util.Optional;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** Truy vấn {@code platform.users}. SQL nằm ở {@code mapper/platform/UserMapper.xml}. */
@Mapper
public interface UserMapper {

	Optional<User> findById(@Param("id") UUID id);

	Optional<User> findByEmail(@Param("email") String email);

	Optional<User> findByPhone(@Param("phoneE164") String phoneE164);

	int insert(User user);

	/** Gán role platform; đã có thì không làm gì, trả 0. */
	int insertPlatformRole(@Param("userId") UUID userId, @Param("roleCode") String roleCode);

	int deletePlatformRoles(@Param("userId") UUID userId);

	/** Bỏ mọi vai tự thêm của nhân viên ClassOS (khi đã là Toàn quyền thì không cần nữa). */
	int deleteStaffRoles(@Param("userId") UUID userId);

	/** So-sánh-và-đặt trạng thái; trả 0 nếu hiện tại không phải {@code expected}. */
	int updateStatus(@Param("id") UUID id, @Param("expected") UserStatus expected, @Param("target") UserStatus target,
			@Param("updatedAt") java.time.OffsetDateTime updatedAt);

	java.util.List<UUID> lockActivePlatformAdmins();

}
