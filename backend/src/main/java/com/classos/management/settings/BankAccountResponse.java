package com.classos.management.settings;

import java.time.OffsetDateTime;

public record BankAccountResponse(String bankBin, String bankName, String accountNumber, String accountName, OffsetDateTime updatedAt) {

	static BankAccountResponse of(BankAccount row) {
		return new BankAccountResponse(row.bankBin, row.bankName, row.accountNumber, row.accountName, row.updatedAt);
	}

}
