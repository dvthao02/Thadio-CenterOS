package com.classos.management.overview;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** Truy vấn gộp chỉ đọc; SQL ở {@code mapper/tenant/OverviewMapper.xml}. */
@Mapper
public interface OverviewMapper {

	List<ClassOverviewRow> classes(@Param("status") String status, @Param("namePattern") String namePattern,
			@Param("assignedUserId") UUID assignedUserId, @Param("todayStart") OffsetDateTime todayStart,
			@Param("limit") int limit, @Param("offset") long offset);

	long countClasses(@Param("status") String status, @Param("namePattern") String namePattern,
			@Param("assignedUserId") UUID assignedUserId);

	/** Giáo viên đang được phân công cho các lớp đã cho. */
	List<NamedLink> teachersOf(@Param("classIds") List<UUID> classIds);

	List<StudentOverviewRow> students(@Param("filter") StudentFilter filter, @Param("limit") int limit, @Param("offset") long offset);

	long countStudents(@Param("filter") StudentFilter filter);

	/** Lớp đang ghi danh của các học viên đã cho, trong phạm vi người gọi. */
	List<NamedLink> classesOf(@Param("studentIds") List<UUID> studentIds, @Param("assignedUserId") UUID assignedUserId);

}
