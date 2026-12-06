package com.classos.management.invoice;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** {@code amount}: chuỗi số nguyên đồng có dấu khác 0 (âm = giảm). */
public record AdjustInvoiceRequest(@NotNull String amount, @NotBlank @Size(max = 500) String reason) {
}
