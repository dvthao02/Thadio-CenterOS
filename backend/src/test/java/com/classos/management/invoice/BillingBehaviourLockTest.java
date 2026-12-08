package com.classos.management.invoice;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.classos.management.attendance.AttendanceStatus;
import com.classos.management.fee.FeePolicyType;
import com.classos.management.invoice.InvoiceCalculator.Result;

/**
 * Khóa hành vi tính tiền đang có (docs/BRD.md). Test ở đây đỏ nghĩa là số tiền phụ huynh phải trả đã đổi: chỉ sửa giá trị mong đợi khi
 * Product Owner đã chốt quy tắc mới.
 */
class BillingBehaviourLockTest {

	private static final BillingPeriod NOVEMBER = BillingPeriod.parse("2026-11");

	private final UUID enrollment = UUID.randomUUID();

	private EnrollmentFact enrolled(String from, String to) {
		return new EnrollmentFact(enrollment, UUID.randomUUID(), "Toán", LocalDate.parse(from), to == null ? null : LocalDate.parse(to));
	}

	private PolicyFact policy(FeePolicyType type, String amount) {
		return new PolicyFact(enrollment, UUID.randomUUID(), "Chính sách", type, new BigDecimal(amount), LocalDate.parse("2026-01-01"), null);
	}

	private void add(List<SessionFact> sessions, AttendanceStatus status, int... days) {
		for (int day : days) {
			sessions.add(new SessionFact(enrollment, UUID.randomUUID(), LocalDate.of(2026, 11, day), status));
		}
	}

	@Test
	@DisplayName("F1: 150.000/buổi, 6 có mặt, 1 đi muộn, 1 vắng có phép = 1.050.000")
	void shouldKeepPostpaidPerSessionExample() {
		List<SessionFact> sessions = new ArrayList<>();
		add(sessions, AttendanceStatus.PRESENT, 2, 4, 9, 11, 16, 18);
		add(sessions, AttendanceStatus.LATE, 23);
		add(sessions, AttendanceStatus.ABSENT_EXCUSED, 25);
		Result result = InvoiceCalculator.calculate(NOVEMBER, List.of(enrolled("2026-09-01", null)),
				List.of(policy(FeePolicyType.PER_SESSION, "150000")), sessions, 0);
		assertThat(result.total()).isEqualByComparingTo("1050000");
	}

	@Test
	@DisplayName("F2 hiện tại: theo tháng thu đủ tháng dù vào học giữa tháng (đổi khi làm đợt chia theo buổi)")
	void shouldKeepFullMonthlyFeeWhenJoiningMidMonth() {
		Result result = InvoiceCalculator.calculate(NOVEMBER, List.of(enrolled("2026-11-20", null)),
				List.of(policy(FeePolicyType.MONTHLY, "800000")), List.of(), 0);
		assertThat(result.total()).isEqualByComparingTo("800000");
	}

	@Test
	@DisplayName("F2 hiện tại: theo tháng không giảm vì vắng")
	void shouldNotReduceMonthlyFeeForAbsence() {
		List<SessionFact> sessions = new ArrayList<>();
		add(sessions, AttendanceStatus.ABSENT_EXCUSED, 2, 4, 9);
		Result result = InvoiceCalculator.calculate(NOVEMBER, List.of(enrolled("2026-09-01", null)),
				List.of(policy(FeePolicyType.MONTHLY, "800000")), sessions, 0);
		assertThat(result.total()).isEqualByComparingTo("800000");
	}

	@Test
	@DisplayName("NH1: nghỉ sau 3 buổi, 150.000/buổi = 450.000; kỳ sau ngày nghỉ không phát sinh")
	void shouldBillOnlyAttendedSessionsBeforeLeaving() {
		List<SessionFact> sessions = new ArrayList<>();
		add(sessions, AttendanceStatus.PRESENT, 2, 4, 9);
		List<EnrollmentFact> left = List.of(enrolled("2026-09-01", "2026-11-10"));
		List<PolicyFact> policies = List.of(policy(FeePolicyType.PER_SESSION, "150000"));
		assertThat(InvoiceCalculator.calculate(NOVEMBER, left, policies, sessions, 0).total()).isEqualByComparingTo("450000");
		assertThat(InvoiceCalculator.calculate(BillingPeriod.parse("2026-12"), left, policies, List.of(), 0).lines()).isEmpty();
	}

}
