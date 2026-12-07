package com.classos.management.attendance;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** SQL ở {@code mapper/tenant/AttendanceMapper.xml}; tên bảng không qualify schema (ADR-019). {@code assignedUserId} khác null thì chỉ thấy lớp tài khoản đó được phân công. */
@Mapper
public interface AttendanceMapper {

	Optional<SessionLock> findSession(@Param("classId") UUID classId, @Param("sessionId") UUID sessionId, @Param("assignedUserId") UUID assignedUserId);

	/** Như {@link #findSession} nhưng khóa dòng buổi học (FOR UPDATE): điểm danh, chốt và điều chỉnh của cùng một buổi xếp hàng. */
	Optional<SessionLock> lockSession(@Param("classId") UUID classId, @Param("sessionId") UUID sessionId, @Param("assignedUserId") UUID assignedUserId);

	/** Ghi danh còn hiệu lực trong {@code date} (từ ngày bắt đầu đến ngày kết thúc, nếu có) kèm bản điểm danh của buổi. */
	List<AttendanceItem> roster(@Param("classId") UUID classId, @Param("sessionId") UUID sessionId, @Param("date") LocalDate date);

	/** Thêm hoặc ghi đè bản điểm danh của (buổi, ghi danh). */
	int upsert(@Param("classId") UUID classId, @Param("sessionId") UUID sessionId, @Param("enrollmentId") UUID enrollmentId,
			@Param("status") AttendanceStatus status, @Param("note") String note, @Param("markedBy") UUID markedBy);

	/** Học viên đang hoạt động có mã điểm danh này (rỗng nếu mã sai hoặc học viên đã lưu trữ). */
	Optional<UUID> findStudentByCheckInCode(@Param("code") String code);

	/** Chốt buổi SCHEDULED → COMPLETED. Trả 0 nếu không còn SCHEDULED. */
	int complete(@Param("classId") UUID classId, @Param("sessionId") UUID sessionId, @Param("completedBy") UUID completedBy);

}
