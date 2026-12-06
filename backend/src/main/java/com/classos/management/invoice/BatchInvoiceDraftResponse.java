package com.classos.management.invoice;

/** {@code skippedIssued}: đã có hóa đơn phát hành cho kỳ; {@code skippedEmpty}: không có khoản phí nào và chưa có nháp. */
public record BatchInvoiceDraftResponse(int created, int refreshed, int skippedIssued, int skippedEmpty) {
}
