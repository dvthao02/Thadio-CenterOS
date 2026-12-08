package com.classos.platform.provisioning;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.classos.audit.AuditAction;
import com.classos.audit.AuditService;
import com.classos.tenancy.registry.Tenant;
import com.classos.tenancy.registry.TenantMapper;
import com.classos.tenancy.registry.TenantStatus;

/**
 * Các bước ghi metadata của worker (nhận job, kết thúc job và đổi trạng thái tenant), mỗi bước một transaction
 * qua pool runtime {@code classos_platform}. Việc tạo schema (DDL) nằm ở {@link TenantSchemaProvisioner}.
 */
@Service
@ConditionalOnProperty(prefix = "classos.provisioning", name = "enabled", havingValue = "true")
class TenantProvisioningStore {

	private static final Logger log = LoggerFactory.getLogger(TenantProvisioningStore.class);

	record Claimed(ProvisionJob job, Tenant tenant) {
	}

	private final ProvisionJobMapper jobMapper;
	private final TenantMapper tenantMapper;
	private final AuditService auditService;
	private final ProvisioningProperties properties;
	private final Clock clock;
	private final SchemaStateMapper schemaStates;

	TenantProvisioningStore(ProvisionJobMapper jobMapper, TenantMapper tenantMapper, AuditService auditService,
			ProvisioningProperties properties, Clock clock, SchemaStateMapper schemaStates) {
		this.jobMapper = jobMapper;
		this.tenantMapper = tenantMapper;
		this.auditService = auditService;
		this.properties = properties;
		this.clock = clock;
		this.schemaStates = schemaStates;
	}

	/** Nhận job kế tiếp (nguyên tử, nhiều worker không nhận trùng). Rỗng nếu không có việc. */
	@Transactional(transactionManager = "platformTransactionManager")
	public Optional<Claimed> claim() {
		OffsetDateTime now = OffsetDateTime.now(clock);
		return jobMapper.claimNext(now, now.plus(properties.lockDuration()))
				.map(job -> new Claimed(job, tenantMapper.findById(job.getTenantId()).orElseThrow()));
	}

	/**
	 * Schema đã sẵn sàng: tenant PROVISIONING sang ACTIVE, job SUCCEEDED, phiên bản schema và audit trong cùng một transaction.
	 * Trả false (và kết thúc job với TENANT_STATE_CHANGED) nếu tenant không còn ở PROVISIONING.
	 */
	@Transactional(transactionManager = "platformTransactionManager")
	public boolean markSucceeded(ProvisionJob job, String schemaVersion) {
		OffsetDateTime now = OffsetDateTime.now(clock);
		if (!stillOwns(job)) {
			return false;
		}
		int changed = tenantMapper.updateStatusIfCurrent(job.getTenantId(), TenantStatus.PROVISIONING, TenantStatus.ACTIVE, now);
		if (changed == 0) {
			jobMapper.finish(job.getId(), ProvisionJobStatus.FAILED, ProvisionErrorCode.TENANT_STATE_CHANGED, now);
			return false;
		}
		jobMapper.finish(job.getId(), ProvisionJobStatus.SUCCEEDED, null, now);
		schemaStates.recordMigrated(job.getTenantId(), schemaVersion, now);
		auditService.record(AuditAction.TENANT_PROVISIONED, job.getTenantId(), job.getTenantId(),
				TenantStatus.PROVISIONING.name(), TenantStatus.ACTIVE.name(), null);
		return true;
	}

	/** Thất bại: job FAILED với mã lỗi; tenant PROVISIONING sang FAILED (nếu còn ở PROVISIONING) kèm audit. */
	@Transactional(transactionManager = "platformTransactionManager")
	public void markFailed(ProvisionJob job, ProvisionErrorCode code) {
		OffsetDateTime now = OffsetDateTime.now(clock);
		if (!stillOwns(job)) {
			return;
		}
		jobMapper.finish(job.getId(), ProvisionJobStatus.FAILED, code, now);
		int changed = tenantMapper.updateStatusIfCurrent(job.getTenantId(), TenantStatus.PROVISIONING, TenantStatus.FAILED, now);
		if (changed > 0) {
			auditService.record(AuditAction.TENANT_PROVISIONING_FAILED, job.getTenantId(), job.getTenantId(),
					TenantStatus.PROVISIONING.name(), TenantStatus.FAILED.name() + " (" + code.name() + ")", null);
		}
	}

	/**
	 * Rào chắn chống worker cũ: chỉ lần nhận hiện tại của job (cùng {@code attempts}, đang RUNNING) được ghi kết quả. Worker bị nhận lại
	 * job do quá hạn khóa mà vẫn chạy tiếp sẽ không ghi đè kết quả của worker mới (review TASK-012). Khóa dòng giữ đến hết transaction.
	 */
	private boolean stillOwns(ProvisionJob job) {
		if (jobMapper.lockIfStillOwned(job.getId(), job.getAttempts()).isPresent()) {
			return true;
		}
		log.warn("Bỏ qua kết quả của worker cũ: job {} đã được nhận lại hoặc đã kết thúc", job.getId());
		return false;
	}

}
