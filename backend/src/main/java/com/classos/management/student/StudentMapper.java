package com.classos.management.student;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.classos.management.shared.RecordStatus;

/** SQL ở {@code mapper/tenant/StudentMapper.xml}; tên bảng không qualify schema (ADR-019). */
@Mapper
public interface StudentMapper {

	/** {@code status} và {@code namePattern} rỗng thì không lọc; {@code namePattern} đã escape bởi SearchText. */
	List<Student> list(@Param("status") RecordStatus status, @Param("namePattern") String namePattern,
			@Param("assignedUserId") UUID assignedUserId, @Param("limit") int limit, @Param("offset") long offset);

	long count(@Param("status") RecordStatus status, @Param("namePattern") String namePattern,
			@Param("assignedUserId") UUID assignedUserId);

	/** {@code assignedUserId} khác null thì chỉ thấy học viên đang học trong lớp tài khoản đó được phân công. */
	Optional<Student> findById(@Param("id") UUID id, @Param("assignedUserId") UUID assignedUserId);

	/** Thêm hồ sơ ACTIVE; id do DB sinh (uuidv7, ADR-006); trả dòng vừa thêm. */
	Student insert(@Param("fullName") String fullName, @Param("birthDate") LocalDate birthDate, @Param("phone") String phone,
			@Param("email") String email, @Param("note") String note);

	/** Khóa lạc quan: trả 0 nếu {@code version} lệch hoặc không tồn tại. */
	int update(@Param("id") UUID id, @Param("fullName") String fullName, @Param("birthDate") LocalDate birthDate,
			@Param("phone") String phone, @Param("email") String email, @Param("note") String note, @Param("version") long version);

	/** Mã điểm danh QR hiện tại của học viên (null nếu không có học viên). */
	Optional<String> findCheckInCode(@Param("id") UUID id);

	/** Đổi sang mã mới ngẫu nhiên, mã cũ vô hiệu ngay. Không đụng {@code version}/{@code updated_at} để không làm hỏng sửa hồ sơ đang mở. */
	Optional<String> rotateCheckInCode(@Param("id") UUID id);

	int updateStatusIfCurrent(@Param("id") UUID id, @Param("expected") RecordStatus expected, @Param("target") RecordStatus target);

}
