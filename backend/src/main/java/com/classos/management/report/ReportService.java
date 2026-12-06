package com.classos.management.report;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.classos.common.error.ApiException;
import com.classos.common.error.ErrorCode;
import com.classos.identity.access.AccessContext;
import com.classos.management.fee.FeeAmount;
import com.classos.management.invoice.BillingPeriod;
import com.classos.management.report.ReportResponses.AttendanceSummary;
import com.classos.management.report.ReportResponses.AttendanceSummaryPage;
import com.classos.management.report.ReportResponses.Collection;
import com.classos.management.report.ReportResponses.CollectionsReport;
import com.classos.management.report.ReportResponses.Receivable;
import com.classos.management.report.ReportResponses.ReceivableSummary;
import com.classos.management.report.ReportResponses.ReceivablesReport;
import com.classos.management.shared.BusinessCalendar;
import com.classos.management.shared.CsvWriter;
import com.classos.management.shared.OrganizationScope;
import com.classos.management.shared.Paging;
import com.classos.management.shared.TenantAuditService;

/**
 * Báo cáo cơ bản (M09): công nợ theo học viên, tiền đã thu theo tháng, chuyên cần theo lớp; mỗi báo cáo có bản CSV an toàn cho Excel (BOM UTF-8, chống
 * CSV injection). Chỉ đọc dữ liệu của tenant hiện tại qua transaction tenant; chỉ role phạm vi toàn tổ chức có {@code report.read}; mỗi lần xuất CSV
 * ghi audit vì chứa dữ liệu cá nhân và tài chính (AGENTS.md §11). Nguồn số liệu giống hệt API hóa đơn/phiếu thu nên không có "hai nguồn chân lý".
 */
@Service
@Profile("!migrate-platform")
@ConditionalOnProperty(prefix = "classos.tenancy", name = "enabled", havingValue = "true", matchIfMissing = true)
public class ReportService {

	static final int MAX_EXPORT_ROWS = 10_000;
	static final int MAX_SPAN_DAYS = 366;

	public record CsvFile(String fileName, byte[] content) {
	}

	private final ReportMapper mapper;
	private final BusinessCalendar calendar;
	private final TenantAuditService audit;

	ReportService(ReportMapper mapper, BusinessCalendar calendar, TenantAuditService audit) {
		this.mapper = mapper;
		this.calendar = calendar;
		this.audit = audit;
	}

	@Transactional(transactionManager = "tenantTransactionManager", readOnly = true)
	public ReceivablesReport receivables(AccessContext access, UUID studentId, String periodFrom, String periodTo, int page, int size) {
		Paging.validate(page, size);
		LocalDate from = periodStart(periodFrom);
		LocalDate to = periodStart(periodTo);
		checkOrder(from, to);
		if (!OrganizationScope.covers(access)) {
			return new ReceivablesReport(List.of(), page, size, 0, new ReceivableSummary(0, "0", "0", "0"));
		}
		List<Receivable> items = mapper.receivables(studentId, from, to, size, Paging.offset(page, size)).stream().map(ReportService::receivable).toList();
		return new ReceivablesReport(items, page, size, mapper.countReceivables(studentId, from, to), summary(mapper.receivableTotals(studentId, from, to)));
	}

	@Transactional(transactionManager = "tenantTransactionManager")
	public CsvFile receivablesCsv(AccessContext access, UUID studentId, String periodFrom, String periodTo) {
		LocalDate from = periodStart(periodFrom);
		LocalDate to = periodStart(periodTo);
		checkOrder(from, to);
		requireScope(access);
		long total = mapper.countReceivables(studentId, from, to);
		checkExportSize(total);
		CsvWriter csv = new CsvWriter().row(List.of("Học viên", "Số hóa đơn", "Kỳ cũ nhất", "Phải thu (VND)", "Đã thu (VND)", "Còn nợ (VND)"));
		for (ReceivableRow row : mapper.receivables(studentId, from, to, MAX_EXPORT_ROWS, 0)) {
			Receivable item = receivable(row);
			csv.row(List.of(item.studentName(), CsvWriter.number(String.valueOf(item.invoiceCount())), item.oldestPeriod(), CsvWriter.number(item.payableTotal()),
					CsvWriter.number(item.paidTotal()), CsvWriter.number(item.outstandingTotal())));
		}
		auditExport(access, "receivables", total);
		return new CsvFile("cong-no.csv", csv.toBytes());
	}

	@Transactional(transactionManager = "tenantTransactionManager", readOnly = true)
	public CollectionsReport collections(AccessContext access, LocalDate from, LocalDate to) {
		checkRange(from, to);
		if (!OrganizationScope.covers(access)) {
			return new CollectionsReport(from, to, List.of(), new Collection("TOTAL", 0, "0", "0", "0"));
		}
		return buildCollections(from, to);
	}

	@Transactional(transactionManager = "tenantTransactionManager")
	public CsvFile collectionsCsv(AccessContext access, LocalDate from, LocalDate to) {
		checkRange(from, to);
		requireScope(access);
		CollectionsReport report = buildCollections(from, to);
		CsvWriter csv = new CsvWriter().row(List.of("Tháng", "Số phiếu thu", "Tiền mặt (VND)", "Chuyển khoản (VND)", "Tổng thu (VND)"));
		for (Collection item : report.items()) {
			csv.row(List.of(item.month(), CsvWriter.number(String.valueOf(item.paymentCount())), CsvWriter.number(item.cashAmount()),
					CsvWriter.number(item.bankTransferAmount()), CsvWriter.number(item.totalAmount())));
		}
		Collection totals = report.totals();
		csv.row(List.of("Tổng", CsvWriter.number(String.valueOf(totals.paymentCount())), CsvWriter.number(totals.cashAmount()),
				CsvWriter.number(totals.bankTransferAmount()), CsvWriter.number(totals.totalAmount())));
		auditExport(access, "collections", report.items().size());
		return new CsvFile("thu-tien.csv", csv.toBytes());
	}

	@Transactional(transactionManager = "tenantTransactionManager", readOnly = true)
	public AttendanceSummaryPage attendance(AccessContext access, LocalDate from, LocalDate to, UUID classId, UUID studentId, int page, int size) {
		Paging.validate(page, size);
		checkRange(from, to);
		if (!OrganizationScope.covers(access)) {
			return new AttendanceSummaryPage(from, to, List.of(), page, size, 0);
		}
		String zone = BusinessCalendar.DEFAULT_ZONE.getId();
		List<AttendanceSummary> items = mapper.attendanceSummary(classId, studentId, from, to, zone, size, Paging.offset(page, size)).stream()
				.map(ReportService::attendance).toList();
		return new AttendanceSummaryPage(from, to, items, page, size, mapper.countAttendanceSummary(classId, studentId, from, to, zone));
	}

	@Transactional(transactionManager = "tenantTransactionManager")
	public CsvFile attendanceCsv(AccessContext access, LocalDate from, LocalDate to, UUID classId, UUID studentId) {
		checkRange(from, to);
		requireScope(access);
		String zone = BusinessCalendar.DEFAULT_ZONE.getId();
		long total = mapper.countAttendanceSummary(classId, studentId, from, to, zone);
		checkExportSize(total);
		CsvWriter csv = new CsvWriter().row(List.of("Lớp", "Học viên", "Có mặt", "Đi muộn", "Vắng có phép", "Vắng không phép", "Tổng buổi"));
		for (AttendanceSummaryRow row : mapper.attendanceSummary(classId, studentId, from, to, zone, MAX_EXPORT_ROWS, 0)) {
			AttendanceSummary item = attendance(row);
			csv.row(List.of(item.className(), item.studentName(), CsvWriter.number(String.valueOf(item.present())), CsvWriter.number(String.valueOf(item.late())),
					CsvWriter.number(String.valueOf(item.absentExcused())), CsvWriter.number(String.valueOf(item.absentUnexcused())),
					CsvWriter.number(String.valueOf(item.total()))));
		}
		auditExport(access, "attendance", total);
		return new CsvFile("chuyen-can.csv", csv.toBytes());
	}

	private CollectionsReport buildCollections(LocalDate from, LocalDate to) {
		List<Collection> items = new ArrayList<>();
		int count = 0;
		BigDecimal cash = BigDecimal.ZERO;
		BigDecimal bank = BigDecimal.ZERO;
		BigDecimal total = BigDecimal.ZERO;
		for (CollectionRow row : mapper.collections(from, to)) {
			items.add(new Collection(YearMonth.from(row.getMonth()).toString(), row.getPaymentCount(), FeeAmount.format(row.getCashAmount()),
					FeeAmount.format(row.getBankTransferAmount()), FeeAmount.format(row.getTotalAmount())));
			count += row.getPaymentCount();
			cash = cash.add(row.getCashAmount());
			bank = bank.add(row.getBankTransferAmount());
			total = total.add(row.getTotalAmount());
		}
		return new CollectionsReport(from, to, List.copyOf(items),
				new Collection("TOTAL", count, FeeAmount.format(cash), FeeAmount.format(bank), FeeAmount.format(total)));
	}

	private void auditExport(AccessContext access, String report, long rows) {
		audit.record(access.userId(), "report.exported", "report", UUID.randomUUID(), null, report + ":" + rows, null);
	}

	private static void checkExportSize(long rows) {
		if (rows > MAX_EXPORT_ROWS) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "Báo cáo có " + rows + " dòng, vượt giới hạn xuất " + MAX_EXPORT_ROWS + ". Hãy thu hẹp bộ lọc.");
		}
	}

	private static void checkRange(LocalDate from, LocalDate to) {
		if (from == null || to == null) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "Báo cáo bắt buộc có from và to (YYYY-MM-DD).");
		}
		if (to.isBefore(from)) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "Khoảng ngày không hợp lệ: to phải không trước from.");
		}
		if (ChronoUnit.DAYS.between(from, to) + 1 > MAX_SPAN_DAYS) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "Khoảng ngày tối đa " + MAX_SPAN_DAYS + " ngày.");
		}
	}

	private static void checkOrder(LocalDate from, LocalDate to) {
		if (from != null && to != null && to.isBefore(from)) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "Khoảng kỳ không hợp lệ: periodTo phải không trước periodFrom.");
		}
	}

	private static LocalDate periodStart(String period) {
		return period == null || period.isBlank() ? null : BillingPeriod.parse(period).start();
	}

	private static void requireScope(AccessContext access) {
		if (!OrganizationScope.covers(access)) {
			throw new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy báo cáo.");
		}
	}

	private static Receivable receivable(ReceivableRow row) {
		return new Receivable(row.getStudentId(), row.getStudentName(), row.getInvoiceCount(), FeeAmount.format(row.getPayableTotal()),
				FeeAmount.format(row.getPaidTotal()), FeeAmount.format(row.getOutstandingTotal()), BillingPeriod.of(row.getOldestPeriod()).toString());
	}

	private static ReceivableSummary summary(ReceivableTotals totals) {
		return new ReceivableSummary(totals.getStudentCount(), FeeAmount.format(totals.getPayableTotal()), FeeAmount.format(totals.getPaidTotal()),
				FeeAmount.format(totals.getOutstandingTotal()));
	}

	private static AttendanceSummary attendance(AttendanceSummaryRow row) {
		int total = row.getPresent() + row.getLate() + row.getAbsentExcused() + row.getAbsentUnexcused();
		return new AttendanceSummary(row.getStudentId(), row.getStudentName(), row.getClassId(), row.getClassName(), row.getPresent(), row.getLate(),
				row.getAbsentExcused(), row.getAbsentUnexcused(), total);
	}

}
