package com.classos.management.shared;

import java.util.UUID;

import org.slf4j.MDC;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.classos.common.web.TraceIdFilter;

/**
 * Ghi nhật ký audit vào schema tenant, BẮT BUỘC cùng transaction với thay đổi nghiệp vụ (MANDATORY): thay đổi bị hoàn tác thì dấu vết cũng
 * bị hoàn tác, và không có thay đổi nào thiếu dấu vết. Không ghi dữ liệu cá nhân, chỉ id và mã trạng thái.
 */
@Service
@Profile("!migrate-platform")
@ConditionalOnProperty(prefix = "classos.tenancy", name = "enabled", havingValue = "true", matchIfMissing = true)
public class TenantAuditService {

	private final TenantAuditMapper mapper;

	TenantAuditService(TenantAuditMapper mapper) {
		this.mapper = mapper;
	}

	@Transactional(transactionManager = "tenantTransactionManager", propagation = Propagation.MANDATORY)
	public void record(UUID actorUserId, String action, String entityType, UUID entityId, String oldValue, String newValue, String reason) {
		mapper.insert(actorUserId, action, entityType, entityId, oldValue, newValue, reason, MDC.get(TraceIdFilter.MDC_KEY));
	}

}
