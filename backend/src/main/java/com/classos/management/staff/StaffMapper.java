package com.classos.management.staff;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** SQL ở {@code mapper/tenant/StaffMapper.xml}; tên bảng không qualify schema (ADR-019). */
@Mapper
public interface StaffMapper {

	/** Mọi hồ sơ giáo viên đã gắn tài khoản. */
	List<TeacherLink> findLinked();

	Optional<TeacherLink> findTeacher(@Param("teacherId") UUID teacherId);

	Optional<UUID> findTeacherIdByUser(@Param("userId") UUID userId);

	/** Gắn tài khoản vào hồ sơ ACTIVE chưa có tài khoản. Trả 0 nếu hồ sơ không còn đủ điều kiện. Vi phạm unique (tài khoản đã gắn hồ sơ khác) ném DuplicateKeyException. */
	int link(@Param("teacherId") UUID teacherId, @Param("userId") UUID userId);

	int unlinkUser(@Param("userId") UUID userId);

}
