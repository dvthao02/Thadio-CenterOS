package com.classos.platform.tenant;

import java.time.LocalDate;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.classos.tenancy.registry.TenantStatus;

/** Danh sách tổ chức có tìm kiếm cho Admin Portal. SQL ở {@code mapper/platform/TenantDirectoryMapper.xml}. */
@Mapper
interface TenantDirectoryMapper {

	List<TenantListRow> search(@Param("status") TenantStatus status, @Param("text") String text,
			@Param("slug") String slug, @Param("digits") String digits, @Param("sort") String sort,
			@Param("today") LocalDate today, @Param("limit") int limit, @Param("offset") long offset);

	long count(@Param("status") TenantStatus status, @Param("text") String text, @Param("slug") String slug,
			@Param("digits") String digits);

}
