package com.classos.management.invoice;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import com.classos.management.fee.FeePolicyType;

/**
 * Tính các dòng hóa đơn của MỘT học viên trong MỘT kỳ từ dữ kiện đã chốt. Hàm thuần: không đọc DB, không đọc đồng hồ, cùng đầu vào luôn cùng kết quả
 * (nên tạo lại nháp là idempotent, BR-006) và dùng BigDecimal số nguyên đồng (BR-007).
 * <p>Quy tắc (theo ủy quyền PO, Q2/Q4, pilot thu sau, không prorate):
 * <ul>
 * <li>Chỉ tính buổi ĐÃ CHỐT có điểm danh; buổi hủy hoặc chưa chốt không tính (chưa chốt được cảnh báo riêng).</li>
 * <li>PER_SESSION: mỗi buổi có mặt/đi muộn/vắng không phép tính một lần theo chính sách có hiệu lực vào NGÀY của buổi đó; vắng có phép không tính.
 * Đổi chính sách giữa kỳ tách thành nhiều dòng, mỗi dòng giữ mức giá lúc đó (BR-005).</li>
 * <li>MONTHLY: một dòng cho mỗi ghi danh có hiệu lực trong kỳ, theo chính sách có hiệu lực vào ngày cuối cùng ghi danh còn hiệu lực trong kỳ; không chia theo ngày.</li>
 * <li>COURSE (trọn khóa) và PACKAGE (gói N buổi): một dòng thu MỘT LẦN trong kỳ chứa ngày bắt đầu gán chính sách; các buổi học trong thời gian hiệu lực
 * đã nằm trong khoản đó nên không tính thêm. Học vượt số buổi của gói không tự tính tiền, chỉ cảnh báo để người dùng gán gói mới.</li>
 * <li>Buổi cần tính phí nhưng không có chính sách hiệu lực hôm đó, hoặc ghi danh không có chính sách nào trong kỳ: không tự đoán giá, chỉ cảnh báo.</li>
 * </ul>
 */
public final class InvoiceCalculator {

	public record Line(UUID enrollmentId, UUID classId, String className, InvoiceItemType type, UUID feePolicyId, String policyName,
			int quantity, BigDecimal unitAmount, BigDecimal amount, String description) {
	}

	public record Warning(String code, UUID enrollmentId, String className, int count, String message) {
	}

	public record Result(List<Line> lines, BigDecimal total, List<Warning> warnings) {
	}

	private static final DecimalFormat MONEY = new DecimalFormat("#,##0", DecimalFormatSymbols.getInstance(Locale.ROOT));

	static {
		DecimalFormatSymbols symbols = new DecimalFormatSymbols(Locale.ROOT);
		symbols.setGroupingSeparator('.');
		MONEY.setDecimalFormatSymbols(symbols);
	}

	private InvoiceCalculator() {
	}

	public static Result calculate(BillingPeriod period, List<EnrollmentFact> enrollments, List<PolicyFact> policies, List<SessionFact> sessions,
			int unclosedSessions) {
		List<Line> lines = new ArrayList<>();
		List<Warning> warnings = new ArrayList<>();
		List<EnrollmentFact> ordered = enrollments.stream()
				.sorted(Comparator.comparing(EnrollmentFact::getClassName).thenComparing(EnrollmentFact::getEffectiveFrom).thenComparing(EnrollmentFact::getEnrollmentId))
				.toList();
		for (EnrollmentFact enrollment : ordered) {
			LocalDate from = max(period.start(), enrollment.getEffectiveFrom());
			LocalDate to = enrollment.getEffectiveTo() == null ? period.end() : min(period.end(), enrollment.getEffectiveTo());
			if (from.isAfter(to)) {
				continue;
			}
			List<PolicyFact> own = policies.stream().filter(policy -> policy.getEnrollmentId().equals(enrollment.getEnrollmentId()))
					.sorted(Comparator.comparing(PolicyFact::getEffectiveFrom)).toList();
			boolean anyPolicy = own.stream().anyMatch(policy -> !policy.getEffectiveFrom().isAfter(to) && (policy.getEffectiveTo() == null || !policy.getEffectiveTo().isBefore(from)));
			if (!anyPolicy) {
				warnings.add(new Warning("ENROLLMENT_WITHOUT_FEE_POLICY", enrollment.getEnrollmentId(), enrollment.getClassName(), 1,
						"Ghi danh vào lớp \"" + enrollment.getClassName() + "\" chưa có chính sách học phí trong kỳ này nên không tính được."));
				continue;
			}
			addMonthlyLine(lines, enrollment, own, to, period);
			addOneTimeLines(lines, warnings, enrollment, own, to, period);
			addSessionLines(lines, warnings, enrollment, own, sessions);
		}
		if (unclosedSessions > 0) {
			warnings.add(new Warning("UNCLOSED_SESSIONS", null, null, unclosedSessions,
					unclosedSessions + " buổi học đã diễn ra trong kỳ nhưng chưa chốt điểm danh nên chưa được tính."));
		}
		BigDecimal total = lines.stream().map(Line::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
		return new Result(List.copyOf(lines), total, List.copyOf(warnings));
	}

	private static void addMonthlyLine(List<Line> lines, EnrollmentFact enrollment, List<PolicyFact> own, LocalDate reference, BillingPeriod period) {
		own.stream().filter(policy -> policy.getPolicyType() == FeePolicyType.MONTHLY && policy.covers(reference)).findFirst().ifPresent(policy -> {
			lines.add(new Line(enrollment.getEnrollmentId(), enrollment.getClassId(), enrollment.getClassName(), InvoiceItemType.MONTHLY_FEE,
					policy.getFeePolicyId(), policy.getPolicyName(), 1, policy.getAmount(), policy.getAmount(),
					enrollment.getClassName() + " — học phí tháng " + period.month().getMonthValue() + "/" + period.month().getYear()));
		});
	}

	private static void addOneTimeLines(List<Line> lines, List<Warning> warnings, EnrollmentFact enrollment, List<PolicyFact> own, LocalDate enrollmentEnd,
			BillingPeriod period) {
		for (PolicyFact policy : own) {
			boolean course = policy.getPolicyType() == FeePolicyType.COURSE;
			boolean pack = policy.getPolicyType() == FeePolicyType.PACKAGE;
			if (!course && !pack) {
				continue;
			}
			LocalDate start = policy.getEffectiveFrom();
			if (!start.isBefore(period.start()) && !start.isAfter(period.end()) && !start.isAfter(enrollmentEnd)) {
				String what = course ? "học phí trọn khóa" : "gói " + policy.getSessionsCount() + " buổi";
				lines.add(new Line(enrollment.getEnrollmentId(), enrollment.getClassId(), enrollment.getClassName(), course ? InvoiceItemType.COURSE_FEE : InvoiceItemType.PACKAGE_FEE,
						policy.getFeePolicyId(), policy.getPolicyName(), 1, policy.getAmount(), policy.getAmount(), enrollment.getClassName() + " — " + what));
			}
			if (pack && policy.getSessionsCount() != null && policy.getUsedSessions() > policy.getSessionsCount()) {
				int over = policy.getUsedSessions() - policy.getSessionsCount();
				warnings.add(new Warning("PACKAGE_SESSIONS_EXCEEDED", enrollment.getEnrollmentId(), enrollment.getClassName(), over,
						"Gói \"" + policy.getPolicyName() + "\" của lớp \"" + enrollment.getClassName() + "\" đã học vượt " + over
								+ " buổi so với " + policy.getSessionsCount() + " buổi đã mua; các buổi này chưa được tính tiền. Hãy gán gói mới."));
			}
		}
	}

	private static void addSessionLines(List<Line> lines, List<Warning> warnings, EnrollmentFact enrollment, List<PolicyFact> own, List<SessionFact> sessions) {
		Map<PolicyFact, Integer> perPolicy = new LinkedHashMap<>();
		int unpriced = 0;
		for (SessionFact session : sessions) {
			if (!session.getEnrollmentId().equals(enrollment.getEnrollmentId()) || !session.getStatus().isBillable()) {
				continue;
			}
			PolicyFact covering = own.stream().filter(policy -> policy.covers(session.getSessionDate())).findFirst().orElse(null);
			if (covering == null) {
				unpriced++;
			}
			else if (covering.getPolicyType() == FeePolicyType.PER_SESSION) {
				perPolicy.merge(covering, 1, Integer::sum);
			}
		}
		perPolicy.forEach((policy, quantity) -> {
			BigDecimal amount = policy.getAmount().multiply(BigDecimal.valueOf(quantity));
			lines.add(new Line(enrollment.getEnrollmentId(), enrollment.getClassId(), enrollment.getClassName(), InvoiceItemType.SESSION_FEE,
					policy.getFeePolicyId(), policy.getPolicyName(), quantity, policy.getAmount(), amount,
					enrollment.getClassName() + " — " + quantity + " buổi × " + MONEY.format(policy.getAmount()) + "đ"));
		});
		if (unpriced > 0) {
			warnings.add(new Warning("SESSIONS_WITHOUT_FEE_POLICY", enrollment.getEnrollmentId(), enrollment.getClassName(), unpriced,
					unpriced + " buổi của lớp \"" + enrollment.getClassName() + "\" cần tính phí nhưng không có chính sách học phí hiệu lực vào ngày học."));
		}
	}

	private static LocalDate max(LocalDate a, LocalDate b) {
		return a.isAfter(b) ? a : b;
	}

	private static LocalDate min(LocalDate a, LocalDate b) {
		return a.isBefore(b) ? a : b;
	}

}
