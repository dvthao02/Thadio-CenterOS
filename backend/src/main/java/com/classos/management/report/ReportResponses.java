package com.classos.management.report;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Phản hồi các báo cáo; tiền là chuỗi số nguyên đồng, kỳ/tháng dạng YYYY-MM. */
public final class ReportResponses {

	private ReportResponses() {
	}

	public record Receivable(UUID studentId, String studentName, int invoiceCount, String payableTotal, String paidTotal, String outstandingTotal,
			String oldestPeriod) {
	}

	public record ReceivableSummary(int studentCount, String payableTotal, String paidTotal, String outstandingTotal) {
	}

	public record ReceivablesReport(List<Receivable> items, int page, int size, long totalItems, ReceivableSummary totals) {
	}

	public record Collection(String month, int paymentCount, String cashAmount, String bankTransferAmount, String totalAmount) {
	}

	public record CollectionsReport(LocalDate from, LocalDate to, List<Collection> items, Collection totals) {
	}

	public record AttendanceSummary(UUID studentId, String studentName, UUID classId, String className, int present, int late, int absentExcused,
			int absentUnexcused, int total) {
	}

	public record AttendanceSummaryPage(LocalDate from, LocalDate to, List<AttendanceSummary> items, int page, int size, long totalItems) {
	}

}
