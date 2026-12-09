package com.classos.platform.subscription;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.context.annotation.Profile;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.classos.audit.AuditAction;
import com.classos.audit.AuditService;
import com.classos.common.auth.AuthenticatedUser;
import com.classos.common.error.ApiException;
import com.classos.common.error.ErrorCode;
import com.classos.platform.subscription.SubscriptionResponses.RenewalItem;
import com.classos.platform.subscription.SubscriptionResponses.Renewals;

/** Đợt thu phí gia hạn: ai sắp hoặc đã hết hạn, dự kiến thu bao nhiêu, ai đã được nhắc. Không gửi tin và không ghi thu. */
@Service
@Profile("!migrate-platform")
class RenewalService {

	private static final int LIMIT = 200;
	private static final int MAX_MONTHS = 36;

	private final SubscriptionMapper mapper;
	private final AuditService audit;
	private final Clock clock;

	RenewalService(SubscriptionMapper mapper, AuditService audit, Clock clock) {
		this.mapper = mapper;
		this.audit = audit;
		this.clock = clock;
	}

	@Transactional(readOnly = true, transactionManager = "platformTransactionManager")
	Renewals list(int months) {
		if (months < 1 || months > MAX_MONTHS) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "Số tháng phải từ 1 đến " + MAX_MONTHS + ".");
		}
		LocalDate today = today();
		BillingSettings settings = mapper.findSettings();
		Map<String, Plan> plans = mapper.listPlans().stream().collect(Collectors.toMap(plan -> plan.code, Function.identity()));
		List<RenewalRow> rows = mapper.renewals(today, today.plusDays(settings.expiringDays), LIMIT + 1);
		BigDecimal total = BigDecimal.ZERO;
		List<RenewalItem> items = new ArrayList<>();
		for (RenewalRow row : rows.subList(0, Math.min(rows.size(), LIMIT))) {
			// Cùng cách chọn gói với tin nhắc phí: gói miễn phí thì tính theo gói dùng thử.
			Plan plan = plans.get(SubscriptionService.FREE.equals(row.planCode) ? settings.trialPlanCode : row.planCode);
			BigDecimal amount = plan.monthlyPrice.signum() > 0 ? plan.monthlyPrice.multiply(BigDecimal.valueOf(months)) : null;
			if (amount != null) {
				total = total.add(amount);
			}
			items.add(new RenewalItem(row.tenantId, row.tenantName, row.slug, plan.name, row.state, row.endsOn,
					ChronoUnit.DAYS.between(today, row.endsOn), amount == null ? null : amount.toPlainString(), row.contactName, row.contactPhone,
					row.lastRemindedAt, row.lastRemindedByName));
		}
		return new Renewals(months, settings.expiringDays, total.toPlainString(), rows.size() > LIMIT, items);
	}

	@Transactional(transactionManager = "platformTransactionManager")
	void markReminded(UUID tenantId) {
		LocalDate today = today();
		Subscription live = mapper.findLive(tenantId)
				.filter(subscription -> subscription.endsOn != null
						&& !subscription.endsOn.isAfter(today.plusDays(mapper.findSettings().expiringDays)))
				.orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_CONFLICT, "Trung tâm này không có gói sắp hoặc đã hết hạn."));
		mapper.insertRenewalReminder(tenantId, live.endsOn, currentActor());
		audit.record(AuditAction.RENEWAL_REMINDED, tenantId, tenantId, null, "endsOn=" + live.endsOn, null);
	}

	private LocalDate today() {
		return LocalDate.now(clock.withZone(SubscriptionService.ZONE));
	}

	private static UUID currentActor() {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		return authentication != null && authentication.getPrincipal() instanceof AuthenticatedUser user ? user.userId() : null;
	}

}
