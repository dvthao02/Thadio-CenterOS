package com.classos.platform.backup;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** SQL ở {@code mapper/platform/BackupMapper.xml}. */
@Mapper
public interface BackupMapper {

	/** Trả null nếu đang có yêu cầu chờ hoặc đang chạy. */
	UUID request(@Param("requestedBy") UUID requestedBy);

	List<BackupRun> list(@Param("limit") int limit, @Param("offset") long offset);

	long count();

	BackupRun findById(@Param("id") UUID id);

	/** Lần sao lưu thành công gần nhất, từ web hoặc script; null nếu chưa có. */
	OffsetDateTime lastSuccessAt();

	/** Nhận yêu cầu đang chờ (một câu lệnh nguyên tử); null nếu không có. */
	UUID claim(@Param("now") OffsetDateTime now);

	int succeed(@Param("id") UUID id, @Param("fileName") String fileName, @Param("sizeBytes") long sizeBytes, @Param("sha256") String sha256,
			@Param("now") OffsetDateTime now);

	int fail(@Param("id") UUID id, @Param("errorCode") String errorCode, @Param("now") OffsetDateTime now);

	/** Đánh dấu lỗi những lần "đang chạy" từ trước {@code startedBefore}: worker đã chết giữa chừng. */
	int failInterrupted(@Param("startedBefore") OffsetDateTime startedBefore, @Param("now") OffsetDateTime now);

}
