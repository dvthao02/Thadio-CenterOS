package com.classos.platform.provisioning;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Optional;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.classos.platform.audit.AuditAction;
import com.classos.platform.audit.AuditService;
import com.classos.platform.tenant.Tenant;
import com.classos.platform.tenant.TenantMapper;
import com.classos.platform.tenant.TenantStatus;

/**
 * Các bước ghi metadata của worker (nhận job, kết thúc job và đổi trạng thái tenant), mỗi bước một transaction
 * qua pool runtime {@code classos_platform}. Việc tạo schema (DDL) nằm ở {@link TenantSchemaProvisioner}.
 */
@Service
@ConditionalOnProperty(prefix = "classos.provisioning", name = "enabled", havingValue = "true")
class TenantProvisioningStore {

	record Claimed(ProvisionJob job, Tenant tenant) {
	}

	private final ProvisionJobMapper jobMapper;
	private final TenantMapper tenantMapper;
	private final AuditService auditService;
	private final ProvisioningProperties properties;
	private final Clock clock;

	TenantProvisioningStore(ProvisionJobMapper jobMapper, TenantMapper tenantMapper, AuditService auditService,
			ProvisioningProperties properties, Clock clock) {
		this.jobMapper = jobMapper;
		this.tenantMapper = tenantMapper;
		this.auditService = auditService;
		this.properties = properties;
		this.clock = clock;
	}

	/** Nhận job kế tiếp (nguyên tử, nhiều worker không nhận trùng). Rỗng nếu không có việc. */
	@Transactional(transactionManager = "platformTransactionManager")
	public Optional<Claimed> claim() {
		OffsetDateTime now = OffsetDateTime.now(clock);
		return jobMapper.claimNext(now, now.plus(properties.lockDuration()))
				.map(job -> new Claimed(job, tenantMapper.findById(job.getTenantId()).orElseThrow()));
	}

	/**
	 * Schema đã sẵn sàng: tenant PROVISIONING sang ACTIVE, job SUCCEEDED và audit trong cùng một transaction.
	 * Trả false (và kết thúc job với TENANT_STATE_CHANGED) nếu tenant không còn ở PROVISIONING.
	 */
	@Transactional(transactionManager = "platformTransactionManager")
	public boolean markSucceeded(ProvisionJob job) {
		OffsetDateTime now = OffsetDateTime.now(clock);
		int changed = tenantMapper.updateStatusIfCurrent(job.getTenantId(), TenantStatus.PROVISIONING, TenantStatus.ACTIVE, now);
		if (changed == 0) {
			jobMapper.finish(job.getId(), ProvisionJobStatus.FAILED, ProvisionErrorCode.TENANT_STATE_CHANGED, now);
			return false;
		}
		jobMapper.finish(job.getId(), ProvisionJobStatus.SUCCEEDED, null, now);
		auditService.record(AuditAction.TENANT_PROVISIONED, job.getTenantId(), job.getTenantId(),
				TenantStatus.PROVISIONING.name(), TenantStatus.ACTIVE.name(), null);
		return true;
	}

	/** Thất bại: job FAILED với mã lỗi; tenant PROVISIONING sang FAILED (nếu còn ở PROVISIONING) kèm audit. */
	@Transactional(transactionManager = "platformTransactionManager")
	public void markFailed(ProvisionJob job, ProvisionErrorCode code) {
		OffsetDateTime now = OffsetDateTime.now(clock);
		jobMapper.finish(job.getId(), ProvisionJobStatus.FAILED, code, now);
		int changed = tenantMapper.updateStatusIfCurrent(job.getTenantId(), TenantStatus.PROVISIONING, TenantStatus.FAILED, now);
		if (changed > 0) {
			auditService.record(AuditAction.TENANT_PROVISIONING_FAILED, job.getTenantId(), job.getTenantId(),
					TenantStatus.PROVISIONING.name(), TenantStatus.FAILED.name() + " (" + code.name() + ")", null);
		}
	}

}
