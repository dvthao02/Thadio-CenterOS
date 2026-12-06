package com.classos.management.classroom;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** SQL ở {@code mapper/tenant/ClassTeacherMapper.xml}; tên bảng không qualify schema (ADR-019). */
@Mapper
public interface ClassTeacherMapper {

	List<ClassTeacher> listByClass(@Param("classId") UUID classId);

	/** {@code assignedUserId} khác null thì chỉ thấy lớp tài khoản đó được phân công. */
	Optional<String> findClassStatus(@Param("classId") UUID classId, @Param("assignedUserId") UUID assignedUserId);

	Optional<String> findTeacherStatus(@Param("teacherId") UUID teacherId);

	/** Thêm hoặc khôi phục phân công. */
	int upsert(@Param("classId") UUID classId, @Param("teacherId") UUID teacherId);

	/** Gỡ phân công đang ACTIVE. Trả 0 nếu không có. */
	int remove(@Param("classId") UUID classId, @Param("teacherId") UUID teacherId);

}
