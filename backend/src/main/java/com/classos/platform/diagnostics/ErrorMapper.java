package com.classos.platform.diagnostics;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** SQL ở {@code mapper/platform/ErrorMapper.xml}. */
@Mapper
public interface ErrorMapper {

	/** Tạo nhóm lỗi nếu chưa có; đã có thì không làm gì. */
	void insertGroup(@Param("error") CapturedError error);

	/** Cộng một lần xảy ra, cập nhật thông tin mới nhất; lỗi đã đánh dấu sửa thì mở lại. Khóa dòng của nhóm. */
	void touchGroup(@Param("error") CapturedError error);

	UUID findIdByFingerprint(@Param("fingerprint") String fingerprint);

	void insertOccurrence(@Param("eventId") UUID eventId, @Param("error") CapturedError error);

	void pruneOccurrences(@Param("eventId") UUID eventId, @Param("keep") int keep);

	long countOpenFrom(@Param("source") String source);

	List<ErrorEvent> list(@Param("status") String status, @Param("source") String source, @Param("text") String text,
			@Param("traceId") String traceId, @Param("limit") int limit, @Param("offset") long offset);

	long count(@Param("status") String status, @Param("source") String source, @Param("text") String text, @Param("traceId") String traceId);

	Optional<ErrorEvent> findById(@Param("id") UUID id);

	List<ErrorOccurrence> occurrences(@Param("eventId") UUID eventId, @Param("limit") int limit);

	int updateStatus(@Param("id") UUID id, @Param("status") String status, @Param("changedBy") UUID changedBy,
			@Param("changedAt") OffsetDateTime changedAt);

	long countOpen();

}
