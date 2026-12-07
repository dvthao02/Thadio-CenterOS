package com.classos.management.payment;

import java.util.UUID;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.classos.common.error.ApiException;
import com.classos.common.error.ErrorCode;
import com.classos.common.qr.VietQr;
import com.classos.identity.access.AccessContext;
import com.classos.management.invoice.Invoice;
import com.classos.management.invoice.InvoiceMapper;
import com.classos.management.invoice.InvoiceStatus;
import com.classos.management.settings.BankAccount;
import com.classos.management.settings.BankAccountMapper;
import com.classos.management.shared.OrganizationScope;

@Service
@Profile("!migrate-platform")
@ConditionalOnProperty(prefix = "classos.tenancy", name = "enabled", havingValue = "true", matchIfMissing = true)
public class PaymentQrService {

	private final InvoiceMapper invoices;
	private final BankAccountMapper bankAccounts;

	PaymentQrService(InvoiceMapper invoices, BankAccountMapper bankAccounts) {
		this.invoices = invoices;
		this.bankAccounts = bankAccounts;
	}

	@Transactional(transactionManager = "tenantTransactionManager", readOnly = true)
	public PaymentQrResponse forInvoice(AccessContext access, UUID invoiceId) {
		if (!OrganizationScope.covers(access)) {
			throw new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy hóa đơn.");
		}
		Invoice invoice = invoices.findById(invoiceId).orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy hóa đơn."));
		if (invoice.getStatus() != InvoiceStatus.ISSUED) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Chỉ hóa đơn đã phát hành mới có mã thanh toán.");
		}
		long outstanding = invoice.getOutstandingTotal().longValueExact();
		if (outstanding <= 0) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Hóa đơn đã thu đủ, không còn khoản phải thu.");
		}
		BankAccount account = bankAccounts.find()
				.orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_CONFLICT, "Tổ chức chưa cấu hình tài khoản nhận tiền (Cài đặt > Tài khoản ngân hàng)."));
		String note = invoice.getInvoiceNumber().replace("-", "");
		return new PaymentQrResponse(invoice.getId(), invoice.getInvoiceNumber(), Long.toString(outstanding), account.bankBin, account.bankName,
				account.accountNumber, account.accountName, note, VietQr.payload(account.bankBin, account.accountNumber, outstanding, note));
	}

}
