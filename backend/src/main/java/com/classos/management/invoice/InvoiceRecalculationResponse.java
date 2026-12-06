package com.classos.management.invoice;

import java.util.List;

/**
 * Xem trước kết quả tính lại theo dữ kiện hiện tại, không ghi gì. {@code currentTotal} là số đang có hiệu lực (tổng nháp, hoặc tổng phát hành + điều chỉnh);
 * {@code difference = calculatedTotal - currentTotal} (dương: hóa đơn đang thiếu). Dùng để quyết định điều chỉnh khi điểm danh/chính sách đổi sau phát hành.
 */
public record InvoiceRecalculationResponse(String calculatedTotal, String currentTotal, String difference, List<InvoiceItemResponse> items,
		List<InvoiceWarningResponse> warnings) {
}
