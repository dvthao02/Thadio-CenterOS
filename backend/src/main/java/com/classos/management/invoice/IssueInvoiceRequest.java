package com.classos.management.invoice;

import jakarta.validation.constraints.NotNull;

/** {@code version} là version của nháp client đã xem; {@code acceptWarnings} xác nhận chấp nhận các cảnh báo khi tính (mặc định không). */
public record IssueInvoiceRequest(@NotNull Long version, Boolean acceptWarnings) {
}
