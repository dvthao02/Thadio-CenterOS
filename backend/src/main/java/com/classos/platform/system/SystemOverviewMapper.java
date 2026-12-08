package com.classos.platform.system;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** Truy vấn chỉ đọc cho System Health và Database. SQL nằm ở {@code mapper/platform/SystemOverviewMapper.xml}. */
@Mapper
interface SystemOverviewMapper {

	JobCounts countJobs();

	/** Lần tạo database gần nhất của mỗi tổ chức chưa lưu trữ; lỗi và đang làm xếp trước. */
	List<ProvisionJobRow> latestJobs(@Param("limit") int limit, @Param("offset") long offset);

	long countLatestJobs();

	/** Tổ chức đã có database (ACTIVE, SUSPENDED); có vấn đề xếp trước. */
	List<SchemaRow> schemas(@Param("latest") String latestVersion, @Param("limit") int limit, @Param("offset") long offset);

	SchemaCounts countSchemas(@Param("latest") String latestVersion);

}
