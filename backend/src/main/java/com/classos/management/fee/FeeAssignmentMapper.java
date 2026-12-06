package com.classos.management.fee;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** SQL ở {@code mapper/tenant/FeeAssignmentMapper.xml}; tên bảng không qualify schema (ADR-019). */
@Mapper
public interface FeeAssignmentMapper {

	/** Khóa dòng ghi danh (FOR UPDATE) để hai lần gán đồng thời cho cùng ghi danh xếp hàng. */
	Optional<EnrollmentRef> lockEnrollment(@Param("classId") UUID classId, @Param("enrollmentId") UUID enrollmentId);

	Optional<EnrollmentRef> findEnrollment(@Param("classId") UUID classId, @Param("enrollmentId") UUID enrollmentId);

	Optional<String> findPolicyStatus(@Param("feePolicyId") UUID feePolicyId);

	List<FeeAssignment> listByEnrollment(@Param("enrollmentId") UUID enrollmentId);

	Optional<FeeAssignment> findLatest(@Param("enrollmentId") UUID enrollmentId);

	/** Đóng dòng đang mở của ghi danh vào {@code closedOn}. */
	int closeOpen(@Param("enrollmentId") UUID enrollmentId, @Param("closedOn") LocalDate closedOn);

	UUID insert(@Param("enrollmentId") UUID enrollmentId, @Param("feePolicyId") UUID feePolicyId, @Param("effectiveFrom") LocalDate effectiveFrom,
			@Param("createdBy") UUID createdBy);

}
