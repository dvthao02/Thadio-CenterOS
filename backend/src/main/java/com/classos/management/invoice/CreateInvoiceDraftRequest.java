package com.classos.management.invoice;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** Tạo hoặc tính lại hóa đơn nháp của học viên trong kỳ {@code period} (YYYY-MM). Gửi lại cùng yêu cầu là idempotent (BR-006). */
public record CreateInvoiceDraftRequest(@NotNull UUID studentId, @NotBlank String period) {
}
