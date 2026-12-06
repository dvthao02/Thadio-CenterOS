package com.classos.platform.provisioning;

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** Truy vấn {@code platform.provision_jobs}. SQL nằm ở {@code mapper/platform/ProvisionJobMapper.xml}. */
@Mapper
public interface ProvisionJobMapper {

	/** Tạo job PENDING. Vi phạm unique "một job mở mỗi tổ chức" ném DuplicateKeyException. */
	int insertPending(@Param("id") UUID id, @Param("tenantId") UUID tenantId);

	/**
	 * Nhận một job: PENDING, hoặc RUNNING đã quá hạn khóa (worker trước đã chết). {@code FOR UPDATE SKIP LOCKED}
	 * nên nhiều worker không bao giờ nhận cùng một job. Tăng số lần nhận và đặt hạn khóa mới. Rỗng nếu không có việc.
	 */
	Optional<ProvisionJob> claimNext(@Param("now") OffsetDateTime now, @Param("lockedUntil") OffsetDateTime lockedUntil);

	/** Kết thúc job đang RUNNING (so-sánh-và-đặt). Trả 0 nếu job không còn RUNNING. */
	int finish(@Param("id") UUID id, @Param("status") ProvisionJobStatus status,
			@Param("errorCode") ProvisionErrorCode errorCode, @Param("now") OffsetDateTime now);

	/**
	 * Rào chắn chống worker cũ (ADR-019, review TASK-012): khóa dòng job nếu NÓ VẪN LÀ lần nhận số {@code attempts} và đang RUNNING.
	 * Mỗi lần nhận tăng {@code attempts} nên worker bị nhận lại (quá hạn khóa) sẽ không còn khớp. Giữ khóa đến hết transaction.
	 */
	Optional<UUID> lockIfStillOwned(@Param("id") UUID id, @Param("attempts") int attempts);

	Optional<ProvisionJob> findLatestByTenant(@Param("tenantId") UUID tenantId);

	Optional<ProvisionJob> findById(@Param("id") UUID id);

}
