package com.classos.management.schedule;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** SQL ở {@code mapper/tenant/ClassSessionMapper.xml}; tên bảng không qualify schema (ADR-019). {@code assignedUserId} khác null thì chỉ thấy lớp tài khoản đó được phân công. */
@Mapper
public interface ClassSessionMapper {

	Optional<String> findClassStatus(@Param("classId") UUID classId, @Param("assignedUserId") UUID assignedUserId);

	/** Khóa dòng lớp (FOR UPDATE) để tạo/đổi buổi của cùng một lớp xếp hàng, nên kiểm tra chồng giờ không bị vượt mặt. */
	Optional<String> lockClassStatus(@Param("classId") UUID classId, @Param("assignedUserId") UUID assignedUserId);

	List<ClassSession> list(@Param("classId") UUID classId, @Param("status") ClassSessionStatus status, @Param("from") OffsetDateTime from,
			@Param("to") OffsetDateTime to, @Param("assignedUserId") UUID assignedUserId, @Param("limit") int limit,
			@Param("offset") long offset);

	long count(@Param("classId") UUID classId, @Param("status") ClassSessionStatus status, @Param("from") OffsetDateTime from,
			@Param("to") OffsetDateTime to, @Param("assignedUserId") UUID assignedUserId);

	Optional<ClassSession> findById(@Param("classId") UUID classId, @Param("id") UUID id);

	/** Có buổi (chưa hủy) của lớp chồng giờ với [startsAt, endsAt), bỏ qua buổi {@code excludedId}. */
	boolean overlapExists(@Param("classId") UUID classId, @Param("startsAt") OffsetDateTime startsAt,
			@Param("endsAt") OffsetDateTime endsAt, @Param("excludedId") UUID excludedId);

	UUID insert(@Param("classId") UUID classId, @Param("startsAt") OffsetDateTime startsAt, @Param("endsAt") OffsetDateTime endsAt,
			@Param("note") String note);

	/** Khóa lạc quan; chỉ buổi SCHEDULED. Trả 0 nếu lệch version hoặc không còn SCHEDULED. */
	int update(@Param("classId") UUID classId, @Param("id") UUID id, @Param("startsAt") OffsetDateTime startsAt,
			@Param("endsAt") OffsetDateTime endsAt, @Param("note") String note, @Param("version") long version);

	/** Hủy buổi đang SCHEDULED (so-sánh-và-đặt). Trả 0 nếu không còn SCHEDULED. */
	int cancel(@Param("classId") UUID classId, @Param("id") UUID id, @Param("reason") String reason);

}
