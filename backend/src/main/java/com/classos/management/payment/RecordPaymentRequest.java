package com.classos.management.payment;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Ghi nhận một khoản thu của một học viên. {@code allocations} bỏ trống = tự phân bổ vào các hóa đơn đã phát hành còn nợ, cũ nhất trước;
 * có thì tổng phải bằng {@code amount}. {@code receivedOn} mặc định hôm nay (không được ở tương lai).
 */
public record RecordPaymentRequest(@NotNull UUID studentId, @NotBlank String amount, @NotNull PaymentMethod method, LocalDate receivedOn,
		@Size(max = 500) String note, @Valid @Size(max = 50) List<AllocationRequest> allocations) {
}
