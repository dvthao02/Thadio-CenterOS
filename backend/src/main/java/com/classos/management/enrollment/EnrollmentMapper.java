package com.classos.management.enrollment;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** SQL ở {@code mapper/tenant/EnrollmentMapper.xml}; tên bảng không qualify schema (ADR-019). */
@Mapper
public interface EnrollmentMapper {

	List<Enrollment> listByClass(@Param("classId") UUID classId, @Param("status") EnrollmentStatus status);

	List<Enrollment> listByStudent(@Param("studentId") UUID studentId, @Param("status") EnrollmentStatus status);

	Optional<Enrollment> findById(@Param("classId") UUID classId, @Param("id") UUID id);

	Optional<String> findClassStatus(@Param("classId") UUID classId);

	Optional<String> findStudentStatus(@Param("studentId") UUID studentId);

	/** Vi phạm unique "một ghi danh ACTIVE cho cùng học viên và lớp" ném DuplicateKeyException (BR-003). */
	UUID insert(@Param("studentId") UUID studentId, @Param("classId") UUID classId, @Param("effectiveFrom") LocalDate effectiveFrom);

	/** Kết thúc ghi danh đang ACTIVE (so-sánh-và-đặt). Trả 0 nếu không còn ACTIVE. */
	int end(@Param("classId") UUID classId, @Param("id") UUID id, @Param("effectiveTo") LocalDate effectiveTo);

}
