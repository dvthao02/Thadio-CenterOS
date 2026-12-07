package com.classos.management.fee;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.classos.management.shared.RecordStatus;

/** SQL ở {@code mapper/tenant/FeePolicyMapper.xml}; tên bảng không qualify schema (ADR-019). */
@Mapper
public interface FeePolicyMapper {

	List<FeePolicy> list(@Param("status") RecordStatus status, @Param("type") FeePolicyType type, @Param("namePattern") String namePattern,
			@Param("limit") int limit, @Param("offset") long offset);

	long count(@Param("status") RecordStatus status, @Param("type") FeePolicyType type, @Param("namePattern") String namePattern);

	Optional<FeePolicy> findById(@Param("id") UUID id);

	FeePolicy insert(@Param("name") String name, @Param("type") FeePolicyType type, @Param("amount") BigDecimal amount,
			@Param("note") String note, @Param("sessionsCount") Integer sessionsCount);

	/** Khóa lạc quan; chỉ tên và ghi chú. */
	int update(@Param("id") UUID id, @Param("name") String name, @Param("note") String note, @Param("version") long version);

	int updateStatusIfCurrent(@Param("id") UUID id, @Param("expected") RecordStatus expected, @Param("target") RecordStatus target);

}
