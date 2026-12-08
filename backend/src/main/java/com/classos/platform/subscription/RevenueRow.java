package com.classos.platform.subscription;

import java.math.BigDecimal;

/** {@code key} là tháng "yyyy-MM" hoặc mã gói; MyBatis điền thẳng vào các trường. */
public class RevenueRow {

	public String key;
	public String name;
	public BigDecimal amount;
	public long payments;

}
