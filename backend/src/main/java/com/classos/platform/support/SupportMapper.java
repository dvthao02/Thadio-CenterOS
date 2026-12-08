package com.classos.platform.support;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** SQL ở {@code mapper/platform/SupportMapper.xml}. */
@Mapper
public interface SupportMapper {

	UUID insertCase(@Param("tenantId") UUID tenantId, @Param("title") String title, @Param("createdBy") UUID createdBy);

	void insertNote(@Param("caseId") UUID caseId, @Param("body") String body, @Param("createdBy") UUID createdBy);

	Optional<SupportCase> findById(@Param("id") UUID id);

	/** Việc chưa xong lên trước, mới cập nhật trước. */
	List<SupportCase> list(@Param("status") String status, @Param("tenantId") UUID tenantId, @Param("limit") int limit, @Param("offset") long offset);

	long count(@Param("status") String status, @Param("tenantId") UUID tenantId);

	List<SupportNote> notes(@Param("caseId") UUID caseId);

	/** Trả 0 khi {@code version} đã cũ. */
	int updateStatus(@Param("id") UUID id, @Param("status") String status, @Param("version") int version);

	void touch(@Param("id") UUID id);

}
