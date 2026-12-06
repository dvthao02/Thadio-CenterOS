package com.classos.management.invoice;

import java.util.List;

import com.classos.management.fee.FeeAmount;

/** Chuyển bản ghi sang phản hồi API: tiền là chuỗi số nguyên đồng, kỳ là YYYY-MM. */
final class InvoiceAssembler {

	private InvoiceAssembler() {
	}

	static InvoiceSummaryResponse summary(Invoice invoice) {
		return new InvoiceSummaryResponse(invoice.getId(), invoice.getStudentId(), invoice.getStudentName(), BillingPeriod.of(invoice.getPeriodStart()).toString(),
				invoice.getStatus(), invoice.getCurrency(), FeeAmount.format(invoice.getTotal()), invoice.getInvoiceNumber(), invoice.getCreatedAt(), invoice.getVersion());
	}

	static InvoiceResponse detail(Invoice invoice, List<InvoiceItem> items, List<InvoiceWarningResponse> warnings) {
		return new InvoiceResponse(invoice.getId(), invoice.getStudentId(), invoice.getStudentName(), BillingPeriod.of(invoice.getPeriodStart()).toString(),
				invoice.getStatus(), invoice.getCurrency(), FeeAmount.format(invoice.getTotal()), invoice.getInvoiceNumber(), invoice.getIssuedAt(),
				invoice.getCreatedAt(), invoice.getUpdatedAt(), invoice.getVersion(), items.stream().map(InvoiceAssembler::item).toList(), warnings);
	}

	static InvoiceItemResponse item(InvoiceItem item) {
		return new InvoiceItemResponse(item.getId(), item.getItemType(), item.getEnrollmentId(), item.getClassId(), item.getClassName(), item.getFeePolicyId(),
				item.getPolicyName(), item.getDescription(), item.getQuantity(), FeeAmount.format(item.getUnitAmount()), FeeAmount.format(item.getAmount()));
	}

	static InvoiceWarningResponse warning(InvoiceCalculator.Warning warning) {
		return new InvoiceWarningResponse(warning.code(), warning.enrollmentId(), warning.className(), warning.count(), warning.message());
	}

}
