package com.classos.management.guardian;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.classos.management.shared.RecordStatus;

/** SQL ở {@code mapper/tenant/GuardianMapper.xml}; tên bảng không qualify schema (ADR-019). */
@Mapper
public interface GuardianMapper {

	List<Guardian> list(@Param("status") RecordStatus status, @Param("namePattern") String namePattern,
			@Param("limit") int limit, @Param("offset") long offset);

	long count(@Param("status") RecordStatus status, @Param("namePattern") String namePattern);

	Optional<Guardian> findById(@Param("id") UUID id);

	Guardian insert(@Param("fullName") String fullName, @Param("phone") String phone, @Param("email") String email);

	int update(@Param("id") UUID id, @Param("fullName") String fullName, @Param("phone") String phone,
			@Param("email") String email, @Param("version") long version);

	/** Gắn tài khoản vào người giám hộ ACTIVE chưa có tài khoản. 0 nếu không còn đủ điều kiện; tài khoản đã gắn người giám hộ khác ném DuplicateKeyException. */
	int linkUser(@Param("id") UUID id, @Param("userId") UUID userId);

	int unlinkUser(@Param("id") UUID id);

	Optional<UUID> findIdByUser(@Param("userId") UUID userId);

	int updateStatusIfCurrent(@Param("id") UUID id, @Param("expected") RecordStatus expected, @Param("target") RecordStatus target);

}
