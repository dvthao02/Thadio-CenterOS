package com.classos.management.classroom;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** SQL ở {@code mapper/tenant/ClassroomMapper.xml}; tên bảng không qualify schema (ADR-019). */
@Mapper
public interface ClassroomMapper {

	List<Classroom> list(@Param("status") ClassStatus status, @Param("namePattern") String namePattern,
			@Param("assignedUserId") UUID assignedUserId, @Param("limit") int limit, @Param("offset") long offset);

	long count(@Param("status") ClassStatus status, @Param("namePattern") String namePattern,
			@Param("assignedUserId") UUID assignedUserId);

	/** {@code assignedUserId} khác null thì chỉ thấy lớp tài khoản đó được phân công. */
	Optional<Classroom> findById(@Param("id") UUID id, @Param("assignedUserId") UUID assignedUserId);

	Optional<UUID> findDefaultBranchId();

	/** Chi nhánh phải tồn tại và ACTIVE. */
	boolean isActiveBranch(@Param("branchId") UUID branchId);

	Classroom insert(@Param("branchId") UUID branchId, @Param("name") String name, @Param("subject") String subject,
			@Param("startsOn") LocalDate startsOn, @Param("endsOn") LocalDate endsOn);

	int update(@Param("id") UUID id, @Param("name") String name, @Param("subject") String subject,
			@Param("startsOn") LocalDate startsOn, @Param("endsOn") LocalDate endsOn, @Param("version") long version);

	int updateStatusIfCurrent(@Param("id") UUID id, @Param("expected") ClassStatus expected, @Param("target") ClassStatus target);

}
