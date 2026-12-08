package com.classos.platform.announcement;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** SQL ở {@code mapper/platform/AnnouncementMapper.xml}. */
@Mapper
public interface AnnouncementMapper {

	UUID insert(@Param("item") Announcement item, @Param("createdBy") UUID createdBy);

	Optional<Announcement> findById(@Param("id") UUID id);

	List<Announcement> list(@Param("limit") int limit, @Param("offset") long offset);

	long count();

	/** Trả 0 khi thông báo đã được gỡ. */
	int stop(@Param("id") UUID id, @Param("stoppedBy") UUID stoppedBy);

	/** Đang trong thời gian hiện, gửi cho mọi trung tâm hoặc riêng trung tâm này. Cảnh báo đứng trước. */
	List<Announcement> visible(@Param("tenantId") UUID tenantId, @Param("today") LocalDate today, @Param("isManager") boolean isManager);

}
