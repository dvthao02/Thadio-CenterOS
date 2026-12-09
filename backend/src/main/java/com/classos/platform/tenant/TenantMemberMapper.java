package com.classos.platform.tenant;

import java.util.List;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** SQL ở {@code mapper/platform/TenantMemberMapper.xml}. */
@Mapper
public interface TenantMemberMapper {

	List<TenantMemberRow> search(@Param("tenantId") UUID tenantId, @Param("guardians") boolean guardians, @Param("text") String text,
			@Param("digits") String digits, @Param("limit") int limit, @Param("offset") long offset);

	long count(@Param("tenantId") UUID tenantId, @Param("guardians") boolean guardians, @Param("text") String text, @Param("digits") String digits);

}
