package com.classos.platform.subscription;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

public final class SaasPaymentResponses {

	private SaasPaymentResponses() {
	}

	/** Số tiền là chuỗi số nguyên đồng. {@code endsOn} là ngày hết hạn của gói do khoản thu này tạo ra. */
	public record PaymentItem(UUID id, String code, String listAmount, UUID tenantId, String tenantName, String planName, int months, String amount, String method, LocalDate receivedOn,
			String note, LocalDate endsOn, String status, String voidReason, OffsetDateTime voidedAt, String recordedByName, OffsetDateTime recordedAt) {
	}

	/** {@code totalAmount} là tổng các khoản còn hiệu lực khớp bộ lọc, không chỉ trang đang xem. */
	public record PaymentPage(List<PaymentItem> items, int page, int size, long totalItems, String totalAmount) {
	}

	/**
	 * Kết quả nếu ghi thu ngay bây giờ. {@code keepsRemainingDays} false khi đổi sang gói khác trong lúc gói cũ còn hạn
	 * (số ngày còn lại của gói cũ không được cộng dồn).
	 */
	public record Preview(String currentPlanName, String currentState, LocalDate currentEndsOn, LocalDate newEndsOn, String suggestedAmount,
			boolean keepsRemainingDays, String listAmount) {
	}

	/** {@code subscriptionRestored} false: gói đã được đổi sau khi ghi khoản này nên không tự hoàn lại, cần kiểm tra tay. */
	public record VoidResult(PaymentItem payment, boolean subscriptionRestored) {
	}

}
