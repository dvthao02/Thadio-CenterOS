package com.classos.management.shared;

import java.util.UUID;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** SQL ở {@code mapper/tenant/TenantAuditMapper.xml}; bảng {@code audit_events} của schema tenant (Q16), runtime chỉ có SELECT/INSERT. */
@Mapper
public interface TenantAuditMapper {

	int insert(@Param("actorUserId") UUID actorUserId, @Param("action") String action, @Param("entityType") String entityType,
			@Param("entityId") UUID entityId, @Param("oldValue") String oldValue, @Param("newValue") String newValue,
			@Param("reason") String reason, @Param("traceId") String traceId);

}
