package com.classos.management.invoice;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;

/** Lập/tính lại nháp cho mọi học viên có ghi danh trong kỳ (tùy chọn chỉ một lớp). */
public record BatchInvoiceDraftRequest(@NotBlank String period, UUID classId) {
}
