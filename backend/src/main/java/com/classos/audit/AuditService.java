package com.classos.audit;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.UUID;

import org.slf4j.MDC;
import org.springframework.context.annotation.Profile;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.classos.common.web.TraceIdFilter;
import com.classos.common.auth.AuthenticatedUser;

/**
 * Ghi nhật ký audit. {@code MANDATORY}: bắt buộc chạy trong transaction của thay đổi nghiệp vụ, nên không thể
 * có thay đổi mà thiếu dấu vết (hoặc dấu vết của thay đổi đã bị hoàn tác).
 * Người thực hiện lấy từ phiên đăng nhập hiện tại; gọi từ dòng lệnh hoặc hệ thống thì để trống.
 */
@Service
@Profile("!migrate-platform")
public class AuditService {

	private final AuditMapper auditMapper;
	private final Clock clock;

	AuditService(AuditMapper auditMapper, Clock clock) {
		this.auditMapper = auditMapper;
		this.clock = clock;
	}

	@Transactional(transactionManager = "platformTransactionManager", propagation = Propagation.MANDATORY)
	public void record(AuditAction action, UUID targetId, UUID tenantId, String oldValue, String newValue, ReasonCode reason) {
		insert(currentActor(), action, targetId, tenantId, oldValue, newValue, reason);
	}

	/** Dùng khi người thực hiện không phải phiên hiện tại, ví dụ lúc đăng nhập; {@code actorUserId} null = chưa xác định được ai. */
	@Transactional(transactionManager = "platformTransactionManager", propagation = Propagation.MANDATORY)
	public void recordAs(UUID actorUserId, AuditAction action, UUID targetId, String newValue) {
		insert(actorUserId, action, targetId, null, null, newValue, null);
	}

	private void insert(UUID actorUserId, AuditAction action, UUID targetId, UUID tenantId, String oldValue, String newValue,
			ReasonCode reason) {
		AuditEvent event = new AuditEvent();
		event.setId(UUID.randomUUID());
		event.setOccurredAt(OffsetDateTime.now(clock));
		event.setActorUserId(actorUserId);
		event.setAction(action.code());
		event.setTargetType(action.targetType());
		event.setTargetId(targetId);
		event.setTenantId(tenantId);
		event.setOldValue(oldValue);
		event.setNewValue(newValue);
		event.setReason(reason);
		event.setTraceId(MDC.get(TraceIdFilter.MDC_KEY));
		auditMapper.insert(event);
	}

	private static UUID currentActor() {
		Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
		if (authentication != null && authentication.getPrincipal() instanceof AuthenticatedUser user) {
			return user.userId();
		}
		return null;
	}

}
