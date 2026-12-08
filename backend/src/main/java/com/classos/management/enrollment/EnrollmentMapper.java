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

	/** {@code assignedUserId} khác null thì chỉ liệt kê ghi danh trong các lớp tài khoản đó được phân công. */
	List<Enrollment> listByStudent(@Param("studentId") UUID studentId, @Param("status") EnrollmentStatus status,
			@Param("assignedUserId") UUID assignedUserId);

	Optional<Enrollment> findById(@Param("classId") UUID classId, @Param("id") UUID id);

	Optional<String> findClassStatus(@Param("classId") UUID classId, @Param("assignedUserId") UUID assignedUserId);

	/** {@code assignedUserId} khác null thì chỉ thấy học viên đang ghi danh ACTIVE trong lớp tài khoản đó được phân công. */
	Optional<String> findStudentStatus(@Param("studentId") UUID studentId, @Param("assignedUserId") UUID assignedUserId);

	/** Vi phạm unique "một ghi danh ACTIVE cho cùng học viên và lớp" ném DuplicateKeyException (BR-003). */
	UUID insert(@Param("studentId") UUID studentId, @Param("classId") UUID classId, @Param("effectiveFrom") LocalDate effectiveFrom);

	/** Kết thúc ghi danh đang ACTIVE (so-sánh-và-đặt). Trả 0 nếu không còn ACTIVE. */
	int end(@Param("classId") UUID classId, @Param("id") UUID id, @Param("effectiveTo") LocalDate effectiveTo);

	boolean hasActive(@Param("studentId") UUID studentId, @Param("classId") UUID classId);

	/** Ngày cuối muộn nhất của ghi danh ĐÃ KẾT THÚC còn giao với khoảng bắt đầu từ {@code from}; rỗng nếu không giao. */
	Optional<LocalDate> latestEndOnOrAfter(@Param("studentId") UUID studentId, @Param("classId") UUID classId, @Param("from") LocalDate from);

	/**
	 * Ngày muộn nhất sau {@code lastDay} mà ghi danh trong phạm vi đã được dùng (bắt đầu hiệu lực hoặc có điểm danh).
	 * Đúng một trong {@code studentId}, {@code classId} khác null.
	 */
	Optional<LocalDate> latestUseAfter(@Param("studentId") UUID studentId, @Param("classId") UUID classId, @Param("lastDay") LocalDate lastDay);

	/** Kết thúc mọi ghi danh trong phạm vi còn kéo dài quá {@code lastDay}; trả số ghi danh đã đổi. */
	int closeAfter(@Param("studentId") UUID studentId, @Param("classId") UUID classId, @Param("lastDay") LocalDate lastDay);

}
