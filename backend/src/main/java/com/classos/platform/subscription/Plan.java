package com.classos.platform.subscription;

import java.math.BigDecimal;

/** Dòng `platform.plans`; MyBatis điền thẳng vào các trường. */
public class Plan {

	public String code;
	public String name;
	public Integer studentLimit;
	public BigDecimal monthlyPrice;
	public int sortOrder;
	public int version;
	public boolean isActive;

}
