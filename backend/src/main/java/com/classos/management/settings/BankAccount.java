package com.classos.management.settings;

import java.time.OffsetDateTime;
import java.util.UUID;

/** Dòng `bank_account`; MyBatis điền thẳng vào các trường. */
public class BankAccount {

	public UUID id;
	public String bankBin;
	public String bankName;
	public String accountNumber;
	public String accountName;
	public UUID updatedBy;
	public OffsetDateTime updatedAt;

}
