package com.classos.platform.audit;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** Chỉ đọc nhật ký. SQL ở {@code mapper/platform/AuditLogMapper.xml}. */
@Mapper
interface AuditLogMapper {

	List<AuditLogEntry> search(@Param("filter") AuditLogFilter filter, @Param("limit") int limit, @Param("offset") long offset);

	long count(@Param("filter") AuditLogFilter filter);

}
