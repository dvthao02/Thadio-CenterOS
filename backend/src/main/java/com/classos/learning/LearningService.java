package com.classos.learning;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.classos.common.error.ApiException;
import com.classos.common.error.ErrorCode;
import com.classos.learning.LearningResponses.AttendanceCounts;
import com.classos.learning.LearningResponses.AttendanceEntry;
import com.classos.learning.LearningResponses.AttendanceResponse;
import com.classos.learning.LearningResponses.ChildSummary;
import com.classos.learning.LearningResponses.ChildrenResponse;
import com.classos.learning.LearningResponses.EnrolledClass;
import com.classos.learning.LearningResponses.InvoiceAdjustment;
import com.classos.learning.LearningResponses.InvoiceDetail;
import com.classos.learning.LearningResponses.InvoiceItem;
import com.classos.learning.LearningResponses.InvoiceList;
import com.classos.learning.LearningResponses.InvoiceSummary;
import com.classos.learning.LearningResponses.PaymentQr;
import com.classos.learning.LearningRows.BankAccountRow;
import com.classos.common.qr.VietQr;
import com.classos.learning.LearningResponses.PaymentAllocation;
import com.classos.learning.LearningResponses.PaymentEntry;
import com.classos.learning.LearningResponses.PaymentList;
import com.classos.learning.LearningResponses.ScheduleResponse;
import com.classos.learning.LearningResponses.ScheduleSession;
import com.classos.learning.LearningRows.AllocationRow;
import com.classos.learning.LearningRows.InvoiceRow;
import com.classos.learning.LearningRows.PaymentRow;

/**
 * Learning Portal (BR-010, SEC-005): mỗi thao tác kiểm tra lại trong CÙNG transaction rằng học viên thuộc người giám hộ ACTIVE của tài khoản
 * hiện tại qua liên kết ACTIVE. Không có liên kết thì 404 (không phân biệt "không tồn tại" với "không phải con bạn", để không dò được ID).
 */
@Service
@Profile("!migrate-platform")
@ConditionalOnProperty(prefix = "classos.tenancy", name = "enabled", havingValue = "true", matchIfMissing = true)
public class LearningService {

	static final ZoneId ZONE = ZoneId.of("Asia/Ho_Chi_Minh");
	static final int MAX_SCHEDULE_DAYS = 93;
	static final int MAX_ATTENDANCE_DAYS = 366;
	static final int DEFAULT_SCHEDULE_DAYS = 30;
	static final int MAX_LIST = 200;

	private final LearningMapper mapper;
	private final Clock clock;

	LearningService(LearningMapper mapper, Clock clock) {
		this.mapper = mapper;
		this.clock = clock;
	}

	@Transactional(transactionManager = "tenantTransactionManager", readOnly = true)
	public ChildrenResponse children(UUID userId) {
		List<ChildSummary> items = mapper.children(userId).stream()
				.map(c -> new ChildSummary(c.studentId, c.fullName, c.birthDate, c.relationship, c.isPrimary,
						mapper.classesOf(c.studentId).stream()
								.map(k -> new EnrolledClass(k.classId, k.className, k.subject, k.effectiveFrom, k.effectiveTo, k.status)).toList()))
				.toList();
		return new ChildrenResponse(items);
	}

	@Transactional(transactionManager = "tenantTransactionManager", readOnly = true)
	public ScheduleResponse schedule(UUID userId, UUID studentId, LocalDate from, LocalDate to) {
		requireLinked(userId, studentId);
		LocalDate start = from != null ? from : today();
		LocalDate end = to != null ? to : start.plusDays(DEFAULT_SCHEDULE_DAYS);
		validateRange(start, end, MAX_SCHEDULE_DAYS);
		List<ScheduleSession> items = mapper.schedule(studentId, start, end, ZONE.getId()).stream()
				.map(s -> new ScheduleSession(s.sessionId, s.classId, s.className, s.startsAt, s.endsAt, s.status, s.note, s.cancelReason)).toList();
		return new ScheduleResponse(start, end, items);
	}

	@Transactional(transactionManager = "tenantTransactionManager", readOnly = true)
	public AttendanceResponse attendance(UUID userId, UUID studentId, LocalDate from, LocalDate to) {
		requireLinked(userId, studentId);
		LocalDate end = to != null ? to : today();
		LocalDate start = from != null ? from : end.minusDays(DEFAULT_SCHEDULE_DAYS);
		validateRange(start, end, MAX_ATTENDANCE_DAYS);
		List<AttendanceEntry> items = mapper.attendance(studentId, start, end, ZONE.getId()).stream()
				.map(a -> new AttendanceEntry(a.sessionId, a.classId, a.className, a.startsAt, a.status)).toList();
		Map<String, Long> byStatus = items.stream().collect(Collectors.groupingBy(AttendanceEntry::status, Collectors.counting()));
		AttendanceCounts totals = new AttendanceCounts(count(byStatus, "PRESENT"), count(byStatus, "LATE"), count(byStatus, "ABSENT_EXCUSED"),
				count(byStatus, "ABSENT_UNEXCUSED"));
		return new AttendanceResponse(start, end, totals, items);
	}

	@Transactional(transactionManager = "tenantTransactionManager", readOnly = true)
	public InvoiceList invoices(UUID userId, UUID studentId) {
		requireLinked(userId, studentId);
		return new InvoiceList(mapper.invoices(studentId, MAX_LIST).stream().map(LearningService::summarize).toList());
	}

	@Transactional(transactionManager = "tenantTransactionManager", readOnly = true)
	public InvoiceDetail invoice(UUID userId, UUID studentId, UUID invoiceId) {
		requireLinked(userId, studentId);
		InvoiceRow row = mapper.invoice(studentId, invoiceId);
		if (row == null) {
			throw notFound();
		}
		List<InvoiceItem> items = mapper.items(invoiceId).stream()
				.map(i -> new InvoiceItem(i.className, i.description, i.quantity, i.unitAmount.toPlainString(), i.amount.toPlainString())).toList();
		List<InvoiceAdjustment> adjustments = mapper.adjustments(invoiceId).stream()
				.map(a -> new InvoiceAdjustment(a.amount.toPlainString(), a.reason, a.createdAt)).toList();
		return new InvoiceDetail(summarize(row), items, adjustments);
	}

	/** Phụ huynh quét để chuyển khoản đúng số còn nợ; cùng kiểm tra liên kết như xem hóa đơn (hóa đơn của bé khác → 404). */
	@Transactional(transactionManager = "tenantTransactionManager", readOnly = true)
	public PaymentQr paymentQr(UUID userId, UUID studentId, UUID invoiceId) {
		requireLinked(userId, studentId);
		InvoiceRow row = mapper.invoice(studentId, invoiceId);
		if (row == null) {
			throw notFound();
		}
		BigDecimal outstanding = row.total.add(row.adjustmentsTotal).subtract(row.paidTotal);
		if (outstanding.signum() <= 0) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Hóa đơn đã thanh toán đủ.");
		}
		BankAccountRow account = mapper.bankAccount();
		if (account == null) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Trung tâm chưa cấu hình tài khoản nhận tiền. Vui lòng liên hệ trung tâm.");
		}
		String note = row.invoiceNumber.replace("-", "");
		return new PaymentQr(invoiceId, row.invoiceNumber, outstanding.toPlainString(), account.bankName, account.accountNumber, account.accountName, note,
				VietQr.payload(account.bankBin, account.accountNumber, outstanding.longValueExact(), note));
	}

	@Transactional(transactionManager = "tenantTransactionManager", readOnly = true)
	public PaymentList payments(UUID userId, UUID studentId) {
		requireLinked(userId, studentId);
		List<PaymentRow> rows = mapper.payments(studentId, MAX_LIST);
		Map<UUID, List<PaymentAllocation>> allocations = Map.of();
		if (!rows.isEmpty()) {
			List<UUID> ids = rows.stream().map(p -> p.id).toList();
			allocations = mapper.allocations(ids).stream().collect(Collectors.groupingBy((AllocationRow a) -> a.paymentId,
					Collectors.mapping(a -> new PaymentAllocation(a.invoiceId, a.invoiceNumber, a.amount.toPlainString()), Collectors.toList())));
		}
		List<PaymentEntry> items = new ArrayList<>();
		for (PaymentRow p : rows) {
			items.add(new PaymentEntry(p.id, p.amount.toPlainString(), p.method, p.receivedOn, p.recordedAt, allocations.getOrDefault(p.id, List.of())));
		}
		return new PaymentList(items);
	}

	private void requireLinked(UUID userId, UUID studentId) {
		if (!mapper.isLinked(userId, studentId)) {
			throw notFound();
		}
	}

	private LocalDate today() {
		return LocalDate.now(clock.withZone(ZONE));
	}

	private static void validateRange(LocalDate from, LocalDate to, int maxDays) {
		if (to.isBefore(from) || ChronoUnit.DAYS.between(from, to) > maxDays) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "Khoảng ngày không hợp lệ: from <= to và tối đa " + maxDays + " ngày.");
		}
	}

	private static int count(Map<String, Long> byStatus, String status) {
		return byStatus.getOrDefault(status, 0L).intValue();
	}

	private static InvoiceSummary summarize(InvoiceRow row) {
		BigDecimal payable = row.total.add(row.adjustmentsTotal);
		BigDecimal outstanding = payable.subtract(row.paidTotal).max(BigDecimal.ZERO);
		String status = row.paidTotal.compareTo(payable) >= 0 ? "PAID" : row.paidTotal.signum() > 0 ? "PARTIAL" : "UNPAID";
		return new InvoiceSummary(row.id, row.invoiceNumber, row.periodStart, row.issuedAt, row.total.toPlainString(), row.adjustmentsTotal.toPlainString(),
				payable.toPlainString(), row.paidTotal.toPlainString(), outstanding.toPlainString(), status);
	}

	private static ApiException notFound() {
		return new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy dữ liệu.");
	}

}
