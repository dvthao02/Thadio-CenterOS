package com.classos.platform.dashboard;

import java.time.OffsetDateTime;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** SQL ở {@code mapper/platform/DashboardMapper.xml}. */
@Mapper
interface DashboardMapper {

	TenantCounts countTenants(@Param("since") OffsetDateTime since);

}
