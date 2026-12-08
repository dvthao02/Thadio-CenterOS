package com.classos.platform.provisioning;

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** Ghi và đọc phiên bản schema của tổ chức. SQL nằm ở {@code mapper/platform/SchemaStateMapper.xml}. */
@Mapper
public interface SchemaStateMapper {

	Optional<TenantSchemaState> find(@Param("tenantId") UUID tenantId);

	int insertIfAbsent(@Param("tenantId") UUID tenantId, @Param("now") OffsetDateTime now);

	int setMigrated(@Param("tenantId") UUID tenantId, @Param("version") String version, @Param("now") OffsetDateTime now);

	int setSeen(@Param("tenantId") UUID tenantId, @Param("version") String version, @Param("now") OffsetDateTime now);

	int setFailed(@Param("tenantId") UUID tenantId, @Param("errorCode") ProvisionErrorCode errorCode,
			@Param("now") OffsetDateTime now);

	/** Tạo hoặc cập nhật thành công và đã qua kiểm tra: ghi phiên bản, xóa lỗi cũ. */
	default void recordMigrated(UUID tenantId, String version, OffsetDateTime now) {
		insertIfAbsent(tenantId, now);
		setMigrated(tenantId, version, now);
	}

	/** Chỉ đọc được phiên bản, không kiểm tra gì thêm: lỗi cũ (nếu có) vẫn giữ. */
	default void recordSeen(UUID tenantId, String version, OffsetDateTime now) {
		insertIfAbsent(tenantId, now);
		setSeen(tenantId, version, now);
	}

	/** Lỗi: giữ phiên bản đã biết, ghi mã lỗi. */
	default void recordFailed(UUID tenantId, ProvisionErrorCode errorCode, OffsetDateTime now) {
		insertIfAbsent(tenantId, now);
		setFailed(tenantId, errorCode, now);
	}

}
