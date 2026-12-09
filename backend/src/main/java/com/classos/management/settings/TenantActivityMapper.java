package com.classos.management.settings;

import java.time.OffsetDateTime;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.classos.tenancy.TenantUsage;

/** SQL ở {@code mapper/tenant/TenantActivityMapper.xml}. Chỉ đếm, không trả bản ghi nào của tổ chức. */
@Mapper
public interface TenantActivityMapper {

	TenantUsage.Activity activity(@Param("sessionsSince") OffsetDateTime sessionsSince, @Param("invoicesSince") OffsetDateTime invoicesSince);

}
