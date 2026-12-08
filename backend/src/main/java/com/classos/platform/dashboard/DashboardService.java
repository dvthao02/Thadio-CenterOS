package com.classos.platform.dashboard;

import java.time.Clock;
import java.time.OffsetDateTime;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.classos.platform.subscription.SubscriptionFilter;
import com.classos.platform.subscription.SubscriptionService;

@Service
@Profile("!migrate-platform")
class DashboardService {

	private static final int UPCOMING_SIZE = 5;

	private final DashboardMapper mapper;
	private final SubscriptionService subscriptions;
	private final Clock clock;

	DashboardService(DashboardMapper mapper, SubscriptionService subscriptions, Clock clock) {
		this.mapper = mapper;
		this.subscriptions = subscriptions;
		this.clock = clock;
	}

	@Transactional(readOnly = true, transactionManager = "platformTransactionManager")
	DashboardResponse get() {
		var counts = new DashboardResponse.SubscriptionCounts(subscriptions.count(SubscriptionFilter.TRIAL),
				subscriptions.count(SubscriptionFilter.ACTIVE), subscriptions.count(SubscriptionFilter.EXPIRING),
				subscriptions.count(SubscriptionFilter.EXPIRED), subscriptions.expiringDays());
		return new DashboardResponse(mapper.countTenants(OffsetDateTime.now(clock).minusDays(30)), counts,
				subscriptions.upcoming(UPCOMING_SIZE));
	}

}
