package com.classos.management.settings;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.classos.common.error.ApiException;
import com.classos.common.error.ErrorCode;
import com.classos.identity.access.AccessContext;
import com.classos.management.shared.OrganizationScope;
import com.classos.management.shared.TenantAuditService;
import com.classos.management.shared.Texts;

@Service
@Profile("!migrate-platform")
@ConditionalOnProperty(prefix = "classos.tenancy", name = "enabled", havingValue = "true", matchIfMissing = true)
public class BankAccountService {

	private final BankAccountMapper mapper;
	private final TenantAuditService audit;

	BankAccountService(BankAccountMapper mapper, TenantAuditService audit) {
		this.mapper = mapper;
		this.audit = audit;
	}

	@Transactional(transactionManager = "tenantTransactionManager", readOnly = true)
	public BankAccountResponse get(AccessContext access) {
		requireScope(access);
		return BankAccountResponse.of(mapper.find().orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "Tổ chức chưa cấu hình tài khoản nhận tiền.")));
	}

	/** Đổi nơi nhận tiền học phí là thao tác nhạy cảm: luôn ghi audit (số tài khoản che bớt) để truy vết khi có sự cố. */
	@Transactional(transactionManager = "tenantTransactionManager")
	public BankAccountResponse save(AccessContext access, BankAccountRequest request) {
		requireScope(access);
		String before = mapper.find().map(BankAccountService::mask).orElse(null);
		BankAccount saved = mapper.upsert(request.bankBin(), Texts.blankToNull(request.bankName()), request.accountNumber(), request.accountName().strip(), access.userId());
		audit.record(access.userId(), "settings.bank_account_changed", "bank_account", saved.id, before, mask(saved), null);
		return BankAccountResponse.of(saved);
	}

	private static String mask(BankAccount row) {
		String number = row.accountNumber;
		return row.bankBin + ":" + "*".repeat(Math.max(0, number.length() - 4)) + number.substring(Math.max(0, number.length() - 4));
	}

	private static void requireScope(AccessContext access) {
		if (!OrganizationScope.covers(access)) {
			throw new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy dữ liệu.");
		}
	}

}
