package com.classos.platform.subscription;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** SQL ở {@code mapper/platform/SaasPaymentMapper.xml}. */
@Mapper
public interface SaasPaymentMapper {

	/** Khóa theo trung tâm đến hết transaction: hai lần ghi thu hoặc hủy của cùng trung tâm xếp hàng, kể cả khi chưa có thuê bao nào để khóa. */
	void lockTenant(@Param("tenantId") UUID tenantId);

	UUID insert(@Param("payment") SaasPayment payment, @Param("idempotencyKey") String idempotencyKey, @Param("recordedBy") UUID recordedBy);

	Optional<SaasPayment> findById(@Param("id") UUID id);

	Optional<SaasPayment> findByIdempotencyKey(@Param("idempotencyKey") String idempotencyKey);

	int markVoided(@Param("id") UUID id, @Param("reason") String reason, @Param("voidedBy") UUID voidedBy);

	/** Có khoản thu còn hiệu lực nào được ghi chồng lên thuê bao này không. */
	boolean existsRecordedAfter(@Param("subscriptionId") UUID subscriptionId);

	/** {@code from}/{@code to} lọc theo ngày nhận tiền, {@code to} không bao gồm. */
	List<SaasPayment> list(@Param("tenantId") UUID tenantId, @Param("from") LocalDate from, @Param("to") LocalDate to,
			@Param("limit") int limit, @Param("offset") long offset);

	long count(@Param("tenantId") UUID tenantId, @Param("from") LocalDate from, @Param("to") LocalDate to);

	/** Tổng tiền các khoản còn hiệu lực khớp bộ lọc. */
	BigDecimal total(@Param("tenantId") UUID tenantId, @Param("from") LocalDate from, @Param("to") LocalDate to);

	/** Mở lại thuê bao đã bị thay thế. */
	int reopenSubscription(@Param("id") UUID id, @Param("status") String status);

}
