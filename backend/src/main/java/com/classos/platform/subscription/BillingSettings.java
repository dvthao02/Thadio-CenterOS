package com.classos.platform.subscription;

/** Dòng duy nhất của `platform.billing_settings`; MyBatis điền thẳng vào các trường. */
public class BillingSettings {

	public int trialDays;
	public String trialPlanCode;
	public int expiringDays;
	public int version;
	/** Tài khoản nhận phí thuê bao; null cả bốn khi chưa khai. */
	public String bankBin;
	public String bankName;
	public String bankAccount;
	public String bankAccountName;

}
