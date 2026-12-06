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

	int updateStatusIfCurrent(@Param("id") UUID id, @Param("expected") RecordStatus expected, @Param("target") RecordStatus target);

}
