package com.classos.platform.subscription;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.text.NumberFormat;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.UUID;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.classos.common.error.ApiException;
import com.classos.common.error.ErrorCode;
import com.classos.common.qr.QrSvg;
import com.classos.common.qr.VietQr;
import com.classos.platform.subscription.SubscriptionResponses.FeeReminder;

/**
 * Soạn tin nhắc phí thuê bao để người vận hành chép gửi qua Zalo, kèm mã VietQR của tài khoản ClassOS.
 * Hệ thống không tự gửi gì và không ghi nhận đã thu: chỉ khi tiền về mới "Ghi thu".
 */
@Service
@Profile("!migrate-platform")
class FeeReminderService {

	private static final int MAX_MONTHS = 36;
	private static final long MAX_QR_AMOUNT = 9_999_999_999L;
	private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

	private final SubscriptionMapper mapper;
	private final Clock clock;

	FeeReminderService(SubscriptionMapper mapper, Clock clock) {
		this.mapper = mapper;
		this.clock = clock;
	}

	/** {@code planCode} trống: dùng gói đang có nếu có thu phí, nếu không thì gói dùng thử. */
	@Transactional(readOnly = true, transactionManager = "platformTransactionManager")
	FeeReminder compose(UUID tenantId, String planCode, int months) {
		if (months < 1 || months > MAX_MONTHS) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "Số tháng phải từ 1 đến " + MAX_MONTHS + ".");
		}
		LocalDate today = LocalDate.now(clock.withZone(SubscriptionService.ZONE));
		SubscriptionOverviewRow center = mapper.overviewOne(tenantId, null, today, today)
				.orElseThrow(() -> new ApiException(ErrorCode.TENANT_NOT_FOUND, "Không tìm thấy tổ chức đang dùng dịch vụ."));
		BillingSettings settings = mapper.findSettings();
		String code = planCode != null && !planCode.isBlank() ? planCode
				: center.planCode != null && !SubscriptionService.FREE.equals(center.planCode) ? center.planCode : settings.trialPlanCode;
		Plan plan = mapper.findPlan(code).orElseThrow(() -> new ApiException(ErrorCode.VALIDATION_FAILED, "Gói dịch vụ không tồn tại: " + code));
		if (plan.monthlyPrice.signum() <= 0) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "Gói miễn phí không có phí để nhắc.");
		}
		BigDecimal amount = plan.monthlyPrice.multiply(BigDecimal.valueOf(months));
		String note = VietQr.sanitizeNote("CLASSOS " + center.slug);

		StringBuilder message = new StringBuilder("Chào ")
				.append(center.contactName == null ? "anh/chị" : center.contactName)
				.append(",\n").append(center.tenantName).append(' ').append(situation(center, today))
				.append("\nPhí gói ").append(plan.name).append(' ').append(months).append(" tháng: ").append(money(amount)).append(" đồng.");
		String qrSvg = null;
		if (settings.bankAccount != null) {
			message.append("\nChuyển khoản: ").append(settings.bankName == null ? "ngân hàng mã " + settings.bankBin : settings.bankName)
					.append(", số ").append(settings.bankAccount).append(", ").append(settings.bankAccountName)
					.append("\nNội dung: ").append(note);
			if (amount.longValue() <= MAX_QR_AMOUNT) {
				qrSvg = new String(QrSvg.render(VietQr.payload(settings.bankBin, settings.bankAccount, amount.longValueExact(), note)),
						StandardCharsets.UTF_8);
			}
		}
		message.append("\nCảm ơn anh/chị.");
		return new FeeReminder(tenantId, center.tenantName, plan.code, plan.name, months, amount.toPlainString(), center.state, center.endsOn,
				center.contactName, center.contactPhone, message.toString(), qrSvg);
	}

	private static String situation(SubscriptionOverviewRow center, LocalDate today) {
		if (center.endsOn == null) {
			return "đang dùng ClassOS.";
		}
		String product = "TRIAL".equals(center.state) ? "đang dùng thử ClassOS, hết hạn ngày " : "đang dùng ClassOS, gói hết hạn ngày ";
		return center.endsOn.isBefore(today) ? "đã hết hạn dùng ClassOS từ ngày " + DATE.format(center.endsOn) + "."
				: product + DATE.format(center.endsOn) + ".";
	}

	private static String money(BigDecimal amount) {
		return NumberFormat.getIntegerInstance(Locale.of("vi", "VN")).format(amount);
	}

}
