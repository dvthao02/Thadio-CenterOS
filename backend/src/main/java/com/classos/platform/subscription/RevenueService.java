package com.classos.platform.subscription;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.classos.common.error.ApiException;
import com.classos.common.error.ErrorCode;
import com.classos.platform.subscription.SubscriptionResponses.Revenue;
import com.classos.platform.subscription.SubscriptionResponses.RevenueByMonth;
import com.classos.platform.subscription.SubscriptionResponses.RevenueByPlan;

/** Doanh thu theo ngày nhận tiền (tiền thực thu, không phải doanh thu kế toán dàn đều theo kỳ). */
@Service
@Profile("!migrate-platform")
class RevenueService {

	private static final int MAX_MONTHS = 36;

	private final RevenueMapper mapper;
	private final Clock clock;

	RevenueService(RevenueMapper mapper, Clock clock) {
		this.mapper = mapper;
		this.clock = clock;
	}

	/** {@code months} tháng gần nhất, tính cả tháng này; tháng không có tiền vẫn có dòng 0. */
	@Transactional(readOnly = true, transactionManager = "platformTransactionManager")
	Revenue report(int months) {
		if (months < 1 || months > MAX_MONTHS) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "Số tháng phải từ 1 đến " + MAX_MONTHS + ".");
		}
		YearMonth current = YearMonth.from(LocalDate.now(clock.withZone(SubscriptionService.ZONE)));
		YearMonth first = current.minusMonths(months - 1L);
		LocalDate from = first.atDay(1);
		LocalDate to = current.plusMonths(1).atDay(1);

		Map<String, RevenueRow> found = mapper.byMonth(from, to).stream().collect(Collectors.toMap(row -> row.key, Function.identity()));
		List<RevenueByMonth> series = new ArrayList<>(months);
		BigDecimal total = BigDecimal.ZERO;
		long count = 0;
		for (YearMonth month = first; !month.isAfter(current); month = month.plusMonths(1)) {
			RevenueRow row = found.get(month.toString());
			BigDecimal amount = row == null ? BigDecimal.ZERO : row.amount;
			long payments = row == null ? 0 : row.payments;
			series.add(new RevenueByMonth(month.toString(), amount.toPlainString(), payments));
			total = total.add(amount);
			count += payments;
		}
		var plans = mapper.byPlan(from, to).stream()
				.map(row -> new RevenueByPlan(row.key, row.name, row.amount.toPlainString(), row.payments))
				.toList();
		return new Revenue(total.toPlainString(), count, series, plans);
	}

}
