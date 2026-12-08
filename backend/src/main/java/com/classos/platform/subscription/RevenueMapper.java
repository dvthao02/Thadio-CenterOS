package com.classos.platform.subscription;

import java.time.LocalDate;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** Số liệu doanh thu thuê bao, chỉ tính khoản còn hiệu lực. SQL ở {@code mapper/platform/RevenueMapper.xml}. */
@Mapper
public interface RevenueMapper {

	/** {@code to} không bao gồm. Chỉ trả những tháng có tiền. */
	List<RevenueRow> byMonth(@Param("from") LocalDate from, @Param("to") LocalDate to);

	List<RevenueRow> byPlan(@Param("from") LocalDate from, @Param("to") LocalDate to);

}
