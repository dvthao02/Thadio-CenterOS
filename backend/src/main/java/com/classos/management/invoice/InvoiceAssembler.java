package com.classos.management.invoice;

import java.util.List;

import com.classos.management.fee.FeeAmount;

/** Chuyển bản ghi sang phản hồi API: tiền là chuỗi số nguyên đồng, kỳ là YYYY-MM. */
final class InvoiceAssembler {

	private InvoiceAssembler() {
	}

	static InvoiceSummaryResponse summary(Invoice invoice) {
		return new InvoiceSummaryResponse(invoice.getId(), invoice.getStudentId(), invoice.getStudentName(), BillingPeriod.of(invoice.getPeriodStart()).toString(),
				invoice.getStatus(), invoice.getCurrency(), FeeAmount.format(invoice.getTotal()), FeeAmount.format(invoice.getPayableTotal()), FeeAmount.format(invoice.getPaidTotal()),
				FeeAmount.format(invoice.getOutstandingTotal()), invoice.getPaymentStatus(), invoice.getInvoiceNumber(), invoice.getCreatedAt(), invoice.getVersion());
	}

	static CollectionResponse.Item collectionItem(Invoice invoice) {
		return new CollectionResponse.Item(invoice.getId(), invoice.getStudentId(), invoice.getStudentName(), invoice.getStatus(), invoice.getVersion(),
				invoice.getInvoiceNumber(), FeeAmount.format(invoice.getPayableTotal()), FeeAmount.format(invoice.getOutstandingTotal()), invoice.getPaymentStatus(),
				invoice.getLastNotifiedAt());
	}

	static InvoiceResponse detail(Invoice invoice, List<InvoiceItem> items, List<InvoiceAdjustment> adjustments, List<InvoiceWarningResponse> warnings) {
		return new InvoiceResponse(invoice.getId(), invoice.getStudentId(), invoice.getStudentName(), BillingPeriod.of(invoice.getPeriodStart()).toString(),
				invoice.getStatus(), invoice.getCurrency(), FeeAmount.format(invoice.getTotal()), FeeAmount.format(invoice.getAdjustmentsTotal()),
				FeeAmount.format(invoice.getPayableTotal()), FeeAmount.format(invoice.getPaidTotal()), FeeAmount.format(invoice.getOutstandingTotal()),
				invoice.getPaymentStatus(), invoice.getInvoiceNumber(), invoice.getIssuedAt(), invoice.getVoidedAt(), invoice.getVoidReason(),
				invoice.getCreatedAt(), invoice.getUpdatedAt(), invoice.getVersion(), items.stream().map(InvoiceAssembler::item).toList(),
				adjustments.stream().map(InvoiceAssembler::adjustment).toList(), warnings);
	}

	static InvoiceItemResponse item(InvoiceItem item) {
		return new InvoiceItemResponse(item.getId(), item.getItemType(), item.getEnrollmentId(), item.getClassId(), item.getClassName(), item.getFeePolicyId(),
				item.getPolicyName(), item.getDescription(), item.getQuantity(), FeeAmount.format(item.getUnitAmount()), FeeAmount.format(item.getAmount()));
	}

	static InvoiceItemResponse item(InvoiceCalculator.Line line) {
		return new InvoiceItemResponse(null, line.type(), line.enrollmentId(), line.classId(), line.className(), line.feePolicyId(), line.policyName(),
				line.description(), line.quantity(), FeeAmount.format(line.unitAmount()), FeeAmount.format(line.amount()));
	}

	static InvoiceAdjustmentResponse adjustment(InvoiceAdjustment adjustment) {
		return new InvoiceAdjustmentResponse(adjustment.getId(), FeeAmount.format(adjustment.getAmount()), adjustment.getReason(), adjustment.getCreatedAt(),
				adjustment.getCreatedBy());
	}

	static InvoiceWarningResponse warning(InvoiceCalculator.Warning warning) {
		return new InvoiceWarningResponse(warning.code(), warning.enrollmentId(), warning.className(), warning.count(), warning.message());
	}

}
