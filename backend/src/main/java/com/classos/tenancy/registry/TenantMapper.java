package com.classos.tenancy.registry;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** Truy vấn {@code platform.tenants}. SQL nằm ở {@code mapper/platform/TenantMapper.xml}. */
@Mapper
public interface TenantMapper {

	Optional<Tenant> findById(@Param("id") UUID id);

	Optional<Tenant> findBySlug(@Param("slug") String slug);

	Optional<Tenant> findBySchemaName(@Param("schemaName") String schemaName);

	/** {@code status} rỗng thì không lọc. */
	List<Tenant> list(@Param("status") TenantStatus status, @Param("limit") int limit, @Param("offset") long offset);

	long count(@Param("status") TenantStatus status);

	int insert(Tenant tenant);

	/** Sửa tên và liên hệ nếu phiên bản chưa đổi; trả 0 nếu người khác đã sửa trước. */
	int updateProfile(@Param("id") UUID id, @Param("expectedVersion") long expectedVersion, @Param("name") String name,
			@Param("contactName") String contactName, @Param("contactPhone") String contactPhone,
			@Param("contactEmail") String contactEmail, @Param("updatedAt") OffsetDateTime updatedAt);

	/**
	 * So sánh-và-đặt nguyên tử: chỉ đổi nếu trạng thái hiện tại đúng là {@code expected}. Trả 0 nếu đã bị
	 * người khác đổi trước, để hai thao tác đồng thời không ghi đè nhau.
	 */
	int updateStatusIfCurrent(@Param("id") UUID id, @Param("expected") TenantStatus expected,
			@Param("target") TenantStatus target, @Param("updatedAt") OffsetDateTime updatedAt);

}
