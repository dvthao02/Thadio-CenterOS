package com.classos.management.payment;

import java.util.UUID;

/** Mã VietQR để thu đúng số còn phải thu của một hóa đơn. {@code transferNote} chứa số hóa đơn để đối soát (và tự khớp sau này). */
public record PaymentQrResponse(UUID invoiceId, String invoiceNumber, String amount, String bankBin, String bankName, String accountNumber,
		String accountName, String transferNote, String payload) {
}
