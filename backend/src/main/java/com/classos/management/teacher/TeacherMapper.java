package com.classos.management.teacher;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** SQL ở {@code mapper/tenant/TeacherMapper.xml}; tên bảng không qualify schema (ADR-019). */
@Mapper
public interface TeacherMapper {

	/** {@code status} rỗng thì không lọc. */
	List<Teacher> list(@Param("status") TeacherStatus status, @Param("limit") int limit, @Param("offset") long offset);

	long count(@Param("status") TeacherStatus status);

	Optional<Teacher> findById(@Param("id") UUID id);

	/** Thêm hồ sơ ACTIVE; id do DB sinh (uuidv7, ADR-006); trả về dòng vừa thêm. */
	Teacher insert(@Param("fullName") String fullName, @Param("phone") String phone, @Param("email") String email);

	/** Khóa lạc quan: chỉ cập nhật nếu {@code version} khớp. Trả 0 nếu lệch hoặc không tồn tại. */
	int update(@Param("id") UUID id, @Param("fullName") String fullName, @Param("phone") String phone,
			@Param("email") String email, @Param("version") long version);

	/** So sánh-và-đặt nguyên tử trạng thái (lưu trữ/khôi phục). Trả 0 nếu trạng thái hiện tại không như mong đợi. */
	int updateStatusIfCurrent(@Param("id") UUID id, @Param("expected") TeacherStatus expected,
			@Param("target") TeacherStatus target);

}
