package com.classos.platform.subscription;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** SQL ở {@code mapper/platform/SubscriptionMapper.xml}. */
@Mapper
public interface SubscriptionMapper {

	List<Plan> listPlans();

	Optional<Plan> findPlan(@Param("code") String code);

	/** Trả 0 khi {@code version} đã cũ. */
	int updatePlan(@Param("code") String code, @Param("name") String name, @Param("studentLimit") Integer studentLimit,
			@Param("monthlyPrice") java.math.BigDecimal monthlyPrice, @Param("isActive") boolean isActive, @Param("version") int version);

	/** Gói mới đang bán, xếp cuối danh sách. */
	void insertPlan(@Param("code") String code, @Param("name") String name, @Param("studentLimit") Integer studentLimit,
			@Param("monthlyPrice") java.math.BigDecimal monthlyPrice);

	BillingSettings findSettings();

	/** Trả 0 khi {@code version} đã cũ. */
	int updateSettings(@Param("trialDays") int trialDays, @Param("trialPlanCode") String trialPlanCode, @Param("expiringDays") int expiringDays,
			@Param("version") int version);

	/** Trả 0 khi {@code version} đã cũ. */
	int updateBankAccount(@Param("bankBin") String bankBin, @Param("bankName") String bankName, @Param("bankAccount") String bankAccount,
			@Param("bankAccountName") String bankAccountName, @Param("version") int version);

	/** Thuê bao đang sống (TRIAL hoặc ACTIVE, kể cả đã quá ngày hết hạn) của tổ chức. */
	Optional<Subscription> findLive(@Param("tenantId") UUID tenantId);

	/** Như {@link #findLive} nhưng khóa dòng đến hết transaction để hai lần đổi gói đồng thời xếp hàng. */
	Optional<Subscription> lockLive(@Param("tenantId") UUID tenantId);

	/** Kết thúc thuê bao sống với trạng thái mới (ENDED khi bị thay thế, CANCELLED khi ngừng). */
	int closeLive(@Param("id") UUID id, @Param("status") String status);

	UUID insert(@Param("tenantId") UUID tenantId, @Param("planCode") String planCode, @Param("status") String status, @Param("startedOn") LocalDate startedOn,
			@Param("endsOn") LocalDate endsOn, @Param("note") String note, @Param("createdBy") UUID createdBy);

	List<SubscriptionOverviewRow> overview(@Param("filter") String filter, @Param("today") LocalDate today,
			@Param("expiringUntil") LocalDate expiringUntil, @Param("limit") int limit, @Param("offset") long offset);

	/** Thuê bao còn sống có hạn đến hết {@code expiringUntil}, hạn gần nhất (kể cả đã quá) trước. */
	List<RenewalRow> renewals(@Param("today") LocalDate today, @Param("expiringUntil") LocalDate expiringUntil, @Param("limit") int limit);

	void insertRenewalReminder(@Param("tenantId") UUID tenantId, @Param("endsOn") LocalDate endsOn, @Param("remindedBy") UUID remindedBy);

	long countOverview(@Param("filter") String filter, @Param("today") LocalDate today, @Param("expiringUntil") LocalDate expiringUntil);

	/** Một tổ chức chưa lưu trữ; {@code filter} để null. */
	java.util.Optional<SubscriptionOverviewRow> overviewOne(@Param("tenantId") UUID tenantId, @Param("filter") String filter,
			@Param("today") LocalDate today, @Param("expiringUntil") LocalDate expiringUntil);

	/** Lịch sử các thuê bao của tổ chức, mới nhất trước. */
	List<Subscription> history(@Param("tenantId") UUID tenantId);

}
