package com.classos.management.guardian;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** SQL ở {@code mapper/tenant/GuardianLinkMapper.xml}; tên bảng không qualify schema (ADR-019). */
@Mapper
public interface GuardianLinkMapper {

	List<GuardianLink> listByStudent(@Param("studentId") UUID studentId);

	Optional<String> findStudentStatus(@Param("studentId") UUID studentId);

	Optional<String> findGuardianStatus(@Param("guardianId") UUID guardianId);

	/** Bỏ cờ "chính" của các liên kết khác của cùng học viên (để đặt người chính mới mà không vi phạm unique). */
	int demoteOtherPrimaries(@Param("studentId") UUID studentId, @Param("guardianId") UUID guardianId);

	/** Thêm liên kết hoặc cập nhật/khôi phục liên kết đã có (kể cả đã thu hồi). */
	int upsert(@Param("studentId") UUID studentId, @Param("guardianId") UUID guardianId,
			@Param("relationship") GuardianRelationship relationship, @Param("isPrimary") boolean isPrimary);

	/** Thu hồi liên kết đang ACTIVE. Trả 0 nếu không có liên kết ACTIVE. */
	int revoke(@Param("studentId") UUID studentId, @Param("guardianId") UUID guardianId);

}
