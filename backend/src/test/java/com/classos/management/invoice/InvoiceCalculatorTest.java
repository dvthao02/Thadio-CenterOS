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

/** FIN-001 (phần miền): tính học phí đúng theo chính sách đã duyệt, snapshot theo ngày, không float. */
class InvoiceCalculatorTest {

	private static final BillingPeriod NOVEMBER = BillingPeriod.parse("2026-11");
	private static final UUID POLICY_150K = UUID.randomUUID();
	private static final UUID POLICY_180K = UUID.randomUUID();
	private static final UUID POLICY_MONTHLY = UUID.randomUUID();

	private final UUID enrollment = UUID.randomUUID();

	private EnrollmentFact enrollment(String className, String from, String to) {
		return new EnrollmentFact(enrollment, UUID.randomUUID(), className, LocalDate.parse(from), to == null ? null : LocalDate.parse(to));
	}

	private PolicyFact perSession(UUID policyId, String amount, String from, String to) {
		return new PolicyFact(enrollment, policyId, "Theo buổi " + amount, FeePolicyType.PER_SESSION, new BigDecimal(amount), LocalDate.parse(from), to == null ? null : LocalDate.parse(to));
	}

	private PolicyFact monthly(String amount, String from, String to) {
		return new PolicyFact(enrollment, POLICY_MONTHLY, "Tháng", FeePolicyType.MONTHLY, new BigDecimal(amount), LocalDate.parse(from), to == null ? null : LocalDate.parse(to));
	}

	private SessionFact session(String date, AttendanceStatus status) {
		return new SessionFact(enrollment, UUID.randomUUID(), LocalDate.parse(date), status);
	}

	private List<SessionFact> sessions(AttendanceStatus status, String... dates) {
		List<SessionFact> list = new ArrayList<>();
		for (String date : dates) {
			list.add(session(date, status));
		}
		return list;
	}

	@Test
	@DisplayName("Ví dụ chuẩn: 8 buổi có mặt × 150.000đ = 1.200.000đ")
	void shouldBillEightPresentSessions() {
		Result result = InvoiceCalculator.calculate(NOVEMBER, List.of(enrollment("Toán 9", "2026-09-01", null)),
				List.of(perSession(POLICY_150K, "150000", "2026-09-01", null)),
				sessions(AttendanceStatus.PRESENT, "2026-11-02", "2026-11-04", "2026-11-09", "2026-11-11", "2026-11-16", "2026-11-18", "2026-11-23", "2026-11-25"), 0);
		assertThat(result.lines()).hasSize(1);
		assertThat(result.lines().get(0).quantity()).isEqualTo(8);
		assertThat(result.lines().get(0).unitAmount()).isEqualByComparingTo("150000");
		assertThat(result.lines().get(0).amount()).isEqualByComparingTo("1200000");
		assertThat(result.lines().get(0).description()).isEqualTo("Toán 9 — 8 buổi × 150.000đ");
		assertThat(result.total()).isEqualByComparingTo("1200000");
		assertThat(result.warnings()).isEmpty();
	}

	@Test
	@DisplayName("Chỉ có mặt, đi muộn và vắng không phép tính phí; vắng có phép thì không (Q2)")
	void shouldBillOnlyBillableStatuses() {
		List<SessionFact> sessions = new ArrayList<>();
		sessions.add(session("2026-11-02", AttendanceStatus.PRESENT));
		sessions.add(session("2026-11-04", AttendanceStatus.LATE));
		sessions.add(session("2026-11-09", AttendanceStatus.ABSENT_UNEXCUSED));
		sessions.add(session("2026-11-11", AttendanceStatus.ABSENT_EXCUSED));
		Result result = InvoiceCalculator.calculate(NOVEMBER, List.of(enrollment("Toán", "2026-09-01", null)),
				List.of(perSession(POLICY_150K, "150000", "2026-09-01", null)), sessions, 0);
		assertThat(result.lines().get(0).quantity()).isEqualTo(3);
		assertThat(result.total()).isEqualByComparingTo("450000");
	}

	@Test
	@DisplayName("Đổi chính sách giữa kỳ: tách dòng theo ngày của buổi, mỗi dòng giữ mức giá lúc đó (BR-005)")
	void shouldSplitLinesWhenPolicyChangesMidPeriod() {
		Result result = InvoiceCalculator.calculate(NOVEMBER, List.of(enrollment("Toán", "2026-09-01", null)),
				List.of(perSession(POLICY_150K, "150000", "2026-09-01", "2026-11-14"), perSession(POLICY_180K, "180000", "2026-11-15", null)),
				sessions(AttendanceStatus.PRESENT, "2026-11-02", "2026-11-09", "2026-11-14", "2026-11-15", "2026-11-23"), 0);
		assertThat(result.lines()).hasSize(2);
		assertThat(result.lines().get(0).feePolicyId()).isEqualTo(POLICY_150K);
		assertThat(result.lines().get(0).quantity()).isEqualTo(3);
		assertThat(result.lines().get(1).feePolicyId()).isEqualTo(POLICY_180K);
		assertThat(result.lines().get(1).quantity()).isEqualTo(2);
		assertThat(result.total()).isEqualByComparingTo(new BigDecimal("150000").multiply(BigDecimal.valueOf(3)).add(new BigDecimal("180000").multiply(BigDecimal.valueOf(2))));
	}

	@Test
	@DisplayName("Chính sách tháng: một dòng, không chia theo ngày; ghi danh kết thúc giữa kỳ dùng chính sách hiệu lực ngày cuối cùng")
	void shouldBillMonthlyOncePerEnrollment() {
		Result full = InvoiceCalculator.calculate(NOVEMBER, List.of(enrollment("Văn", "2026-09-01", null)),
				List.of(monthly("1200000", "2026-09-01", null)), sessions(AttendanceStatus.PRESENT, "2026-11-02", "2026-11-09"), 0);
		assertThat(full.lines()).hasSize(1);
		assertThat(full.lines().get(0).type()).isEqualTo(InvoiceItemType.MONTHLY_FEE);
		assertThat(full.lines().get(0).description()).isEqualTo("Văn — học phí tháng 11/2026");
		assertThat(full.total()).isEqualByComparingTo("1200000");

		Result endedMidMonth = InvoiceCalculator.calculate(NOVEMBER, List.of(enrollment("Văn", "2026-09-01", "2026-11-10")),
				List.of(monthly("1200000", "2026-09-01", null)), List.of(), 0);
		assertThat(endedMidMonth.total()).isEqualByComparingTo("1200000");

		Result switched = InvoiceCalculator.calculate(NOVEMBER, List.of(enrollment("Văn", "2026-09-01", null)),
				List.of(monthly("1200000", "2026-09-01", "2026-11-14"), perSession(POLICY_150K, "150000", "2026-11-15", null)),
				sessions(AttendanceStatus.PRESENT, "2026-11-16"), 0);
		// Ngày cuối kỳ thuộc chính sách theo buổi: không tính phí tháng; buổi 16/11 thuộc chính sách theo buổi nên tính 150.000.
		assertThat(switched.lines()).hasSize(1);
		assertThat(switched.lines().get(0).type()).isEqualTo(InvoiceItemType.SESSION_FEE);
		assertThat(switched.total()).isEqualByComparingTo("150000");
	}

	@Test
	@DisplayName("Buổi nằm trong chính sách tháng không bị tính thêm theo buổi")
	void shouldNotDoubleChargeSessionsUnderMonthlyPolicy() {
		Result result = InvoiceCalculator.calculate(NOVEMBER, List.of(enrollment("Văn", "2026-09-01", null)),
				List.of(monthly("1000000", "2026-09-01", null)), sessions(AttendanceStatus.PRESENT, "2026-11-02", "2026-11-04", "2026-11-09"), 0);
		assertThat(result.lines()).hasSize(1);
		assertThat(result.total()).isEqualByComparingTo("1000000");
	}

	@Test
	@DisplayName("Ghi danh ngoài kỳ không tính: bắt đầu sau kỳ, hoặc kết thúc trước kỳ")
	void shouldIgnoreEnrollmentsOutsidePeriod() {
		Result result = InvoiceCalculator.calculate(NOVEMBER,
				List.of(enrollment("Sau kỳ", "2026-12-01", null), enrollment("Trước kỳ", "2026-01-01", "2026-10-31")),
				List.of(monthly("1000000", "2026-01-01", null)), List.of(), 0);
		assertThat(result.lines()).isEmpty();
		assertThat(result.total()).isEqualByComparingTo("0");
		assertThat(result.warnings()).isEmpty();
	}

	@Test
	@DisplayName("Không tự đoán giá: ghi danh chưa có chính sách và buổi không có chính sách hiệu lực chỉ sinh cảnh báo")
	void shouldWarnInsteadOfGuessingPrices() {
		Result noPolicy = InvoiceCalculator.calculate(NOVEMBER, List.of(enrollment("Toán", "2026-09-01", null)), List.of(),
				sessions(AttendanceStatus.PRESENT, "2026-11-02"), 0);
		assertThat(noPolicy.lines()).isEmpty();
		assertThat(noPolicy.warnings()).extracting(InvoiceCalculator.Warning::code).containsExactly("ENROLLMENT_WITHOUT_FEE_POLICY");

		Result gap = InvoiceCalculator.calculate(NOVEMBER, List.of(enrollment("Toán", "2026-09-01", null)),
				List.of(perSession(POLICY_150K, "150000", "2026-11-10", null)), sessions(AttendanceStatus.PRESENT, "2026-11-02", "2026-11-12"), 0);
		assertThat(gap.total()).isEqualByComparingTo("150000");
		assertThat(gap.warnings()).hasSize(1);
		assertThat(gap.warnings().get(0).code()).isEqualTo("SESSIONS_WITHOUT_FEE_POLICY");
		assertThat(gap.warnings().get(0).count()).isEqualTo(1);
	}

	@Test
	@DisplayName("Buổi chưa chốt được cảnh báo kèm số lượng; không làm đổi tiền")
	void shouldWarnAboutUnclosedSessions() {
		Result result = InvoiceCalculator.calculate(NOVEMBER, List.of(enrollment("Toán", "2026-09-01", null)),
				List.of(perSession(POLICY_150K, "150000", "2026-09-01", null)), sessions(AttendanceStatus.PRESENT, "2026-11-02"), 3);
		assertThat(result.total()).isEqualByComparingTo("150000");
		assertThat(result.warnings()).hasSize(1);
		assertThat(result.warnings().get(0).code()).isEqualTo("UNCLOSED_SESSIONS");
		assertThat(result.warnings().get(0).count()).isEqualTo(3);
	}

	@Test
	@DisplayName("Nhiều ghi danh: dòng xếp theo tên lớp, tổng là tổng chính xác các dòng; buổi của ghi danh khác không lẫn")
	void shouldCombineMultipleEnrollments() {
		UUID other = UUID.randomUUID();
		EnrollmentFact math = new EnrollmentFact(enrollment, UUID.randomUUID(), "Toán", LocalDate.parse("2026-09-01"), null);
		EnrollmentFact english = new EnrollmentFact(other, UUID.randomUUID(), "Anh", LocalDate.parse("2026-09-01"), null);
		List<PolicyFact> policies = List.of(perSession(POLICY_150K, "150000", "2026-09-01", null),
				new PolicyFact(other, POLICY_180K, "Anh 180k", FeePolicyType.PER_SESSION, new BigDecimal("180000"), LocalDate.parse("2026-09-01"), null));
		List<SessionFact> sessions = new ArrayList<>(sessions(AttendanceStatus.PRESENT, "2026-11-02", "2026-11-09"));
		sessions.add(new SessionFact(other, UUID.randomUUID(), LocalDate.parse("2026-11-03"), AttendanceStatus.LATE));
		Result result = InvoiceCalculator.calculate(NOVEMBER, List.of(math, english), policies, sessions, 0);
		assertThat(result.lines()).extracting(InvoiceCalculator.Line::className).containsExactly("Anh", "Toán");
		assertThat(result.lines().get(0).amount()).isEqualByComparingTo("180000");
		assertThat(result.lines().get(1).amount()).isEqualByComparingTo("300000");
		assertThat(result.total()).isEqualByComparingTo("480000");
	}

	@Test
	@DisplayName("Idempotent: cùng đầu vào cho đúng cùng kết quả; không có buổi nào thì không có dòng")
	void shouldBeDeterministic() {
		List<EnrollmentFact> enrollments = List.of(enrollment("Toán", "2026-09-01", null));
		List<PolicyFact> policies = List.of(perSession(POLICY_150K, "150000", "2026-09-01", null));
		List<SessionFact> sessions = sessions(AttendanceStatus.PRESENT, "2026-11-02", "2026-11-09");
		assertThat(InvoiceCalculator.calculate(NOVEMBER, enrollments, policies, sessions, 0))
				.isEqualTo(InvoiceCalculator.calculate(NOVEMBER, enrollments, policies, sessions, 0));
		assertThat(InvoiceCalculator.calculate(NOVEMBER, enrollments, policies, List.of(), 0).lines()).isEmpty();
	}

	@Test
	@DisplayName("Số lớn không tràn và không sai số: 200 buổi × 999.999.999đ")
	void shouldHandleLargeAmountsExactly() {
		List<SessionFact> sessions = new ArrayList<>();
		for (int i = 0; i < 200; i++) {
			sessions.add(session("2026-11-02", AttendanceStatus.PRESENT));
		}
		Result result = InvoiceCalculator.calculate(NOVEMBER, List.of(enrollment("Toán", "2026-09-01", null)),
				List.of(perSession(POLICY_150K, "999999999", "2026-09-01", null)), sessions, 0);
		assertThat(result.total()).isEqualByComparingTo("199999999800");
	}

	@Test
	@DisplayName("Kỳ tính phí: chỉ nhận YYYY-MM hợp lệ")
	void shouldParseBillingPeriod() {
		assertThat(BillingPeriod.parse("2026-02").end()).isEqualTo(LocalDate.parse("2026-02-28"));
		assertThat(BillingPeriod.parse("2028-02").end()).isEqualTo(LocalDate.parse("2028-02-29"));
		assertThat(BillingPeriod.parse("2026-11").start()).isEqualTo(LocalDate.parse("2026-11-01"));
		for (String bad : new String[] { null, "", "2026-13", "2026-00", "2026-1", "26-11", "2026/11", "2026-11-01", " 2026-11" }) {
			org.assertj.core.api.Assertions.assertThatThrownBy(() -> BillingPeriod.parse(bad)).isInstanceOf(com.classos.common.error.ApiException.class);
		}
	}


	private PolicyFact oneTime(FeePolicyType type, String amount, String from, String to, Integer sessionsCount, int used) {
		return new PolicyFact(enrollment, UUID.randomUUID(), type == FeePolicyType.COURSE ? "Trọn khóa" : "Gói", type, new BigDecimal(amount), LocalDate.parse(from),
				to == null ? null : LocalDate.parse(to), sessionsCount, used);
	}

	@Test
	@DisplayName("Trọn khóa: thu một lần ở kỳ bắt đầu gán; kỳ sau và các buổi học trong khóa không tính thêm")
	void shouldBillCourseOnlyInStartingPeriod() {
		PolicyFact course = oneTime(FeePolicyType.COURSE, "3000000", "2026-11-05", null, null, 0);
		Result start = InvoiceCalculator.calculate(NOVEMBER, List.of(enrollment("Luyện thi", "2026-11-05", null)), List.of(course),
				sessions(AttendanceStatus.PRESENT, "2026-11-09", "2026-11-16"), 0);
		assertThat(start.lines()).hasSize(1);
		assertThat(start.lines().get(0).type()).isEqualTo(InvoiceItemType.COURSE_FEE);
		assertThat(start.lines().get(0).amount()).isEqualByComparingTo("3000000");
		assertThat(start.lines().get(0).description()).isEqualTo("Luyện thi — học phí trọn khóa");
		assertThat(start.warnings()).isEmpty();

		Result next = InvoiceCalculator.calculate(BillingPeriod.parse("2026-12"), List.of(enrollment("Luyện thi", "2026-11-05", null)), List.of(course),
				sessions(AttendanceStatus.PRESENT, "2026-12-02", "2026-12-09"), 0);
		assertThat(next.lines()).isEmpty();
		assertThat(next.warnings()).isEmpty();
		Result before = InvoiceCalculator.calculate(BillingPeriod.parse("2026-10"), List.of(enrollment("Luyện thi", "2026-10-01", null)), List.of(course), List.of(), 0);
		assertThat(before.lines()).isEmpty();
	}

	@Test
	@DisplayName("Gói N buổi: một dòng ở kỳ bắt đầu gán, ghi rõ số buổi; còn buổi trong gói thì không cảnh báo")
	void shouldBillPackageOnce() {
		Result result = InvoiceCalculator.calculate(NOVEMBER, List.of(enrollment("IELTS", "2026-11-01", null)),
				List.of(oneTime(FeePolicyType.PACKAGE, "2400000", "2026-11-01", null, 12, 4)), sessions(AttendanceStatus.PRESENT, "2026-11-02", "2026-11-04"), 0);
		assertThat(result.lines()).hasSize(1);
		assertThat(result.lines().get(0).type()).isEqualTo(InvoiceItemType.PACKAGE_FEE);
		assertThat(result.lines().get(0).description()).isEqualTo("IELTS — gói 12 buổi");
		assertThat(result.total()).isEqualByComparingTo("2400000");
		assertThat(result.warnings()).isEmpty();
	}

	@Test
	@DisplayName("Học vượt số buổi của gói: không tự tính tiền, chỉ cảnh báo kèm số buổi vượt (cả ở kỳ sau khi không còn dòng gói)")
	void shouldWarnWhenPackageExceeded() {
		PolicyFact pack = oneTime(FeePolicyType.PACKAGE, "2400000", "2026-11-01", null, 12, 14);
		Result later = InvoiceCalculator.calculate(BillingPeriod.parse("2026-12"), List.of(enrollment("IELTS", "2026-11-01", null)), List.of(pack),
				sessions(AttendanceStatus.PRESENT, "2026-12-02", "2026-12-04"), 0);
		assertThat(later.lines()).isEmpty();
		assertThat(later.warnings()).hasSize(1);
		assertThat(later.warnings().get(0).code()).isEqualTo("PACKAGE_SESSIONS_EXCEEDED");
		assertThat(later.warnings().get(0).count()).isEqualTo(2);
	}

	@Test
	@DisplayName("Đổi từ theo buổi sang trọn khóa giữa kỳ: các buổi trước ngày gán tính theo buổi, từ ngày gán chỉ có dòng trọn khóa")
	void shouldMixPerSessionBeforeCourse() {
		Result result = InvoiceCalculator.calculate(NOVEMBER, List.of(enrollment("Toán", "2026-09-01", null)),
				List.of(perSession(POLICY_150K, "150000", "2026-09-01", "2026-11-14"), oneTime(FeePolicyType.COURSE, "2000000", "2026-11-15", null, null, 0)),
				sessions(AttendanceStatus.PRESENT, "2026-11-02", "2026-11-09", "2026-11-16", "2026-11-23"), 0);
		assertThat(result.lines()).hasSize(2);
		assertThat(result.lines().stream().map(InvoiceCalculator.Line::type)).containsExactlyInAnyOrder(InvoiceItemType.SESSION_FEE, InvoiceItemType.COURSE_FEE);
		assertThat(result.total()).isEqualByComparingTo("2300000");
	}

}
