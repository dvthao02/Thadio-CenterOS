package com.classos.platform.provisioning;

import java.util.Optional;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import com.classos.common.web.TraceIdFilter;
import com.classos.tenancy.registry.Tenant;
import com.classos.tenancy.registry.TenantStatus;

/**
 * Xử lý một job tạo schema từ đầu đến cuối. Cố ý KHÔNG có {@code @Transactional}: việc DDL không nằm trong transaction
 * của platform; mỗi bước ghi metadata tự có transaction riêng ({@link TenantProvisioningStore}). Nếu tiến trình chết giữa
 * chừng, job hết hạn khóa và được nhận lại; mọi bước DDL idempotent nên chạy lại là an toàn.
 */
@Service
@ConditionalOnProperty(prefix = "classos.provisioning", name = "enabled", havingValue = "true")
public class TenantProvisioningService {

	private static final Logger log = LoggerFactory.getLogger(TenantProvisioningService.class);

	private final TenantProvisioningStore store;
	private final TenantSchemaProvisioner provisioner;
	private final ProvisioningProperties properties;

	TenantProvisioningService(TenantProvisioningStore store, TenantSchemaProvisioner provisioner,
			ProvisioningProperties properties) {
		this.store = store;
		this.provisioner = provisioner;
		this.properties = properties;
	}

	/** Nhận và xử lý đúng một job. Trả false nếu không có việc. */
	public boolean processNext() {
		Optional<TenantProvisioningStore.Claimed> claimed = store.claim();
		if (claimed.isEmpty()) {
			return false;
		}
		ProvisionJob job = claimed.get().job();
		Tenant tenant = claimed.get().tenant();
		// Mỗi job một traceId để log và audit của lần chạy này đối chiếu được với nhau.
		MDC.put(TraceIdFilter.MDC_KEY, UUID.randomUUID().toString().replace("-", ""));
		try {
			run(job, tenant);
		}
		finally {
			MDC.remove(TraceIdFilter.MDC_KEY);
		}
		return true;
	}

	private void run(ProvisionJob job, Tenant tenant) {
		log.info("Bắt đầu tạo schema cho tenant {} (job {}, lần {})", tenant.getId(), job.getId(), job.getAttempts());
		String schemaVersion;
		try {
			if (job.getAttempts() > properties.maxAttempts()) {
				throw new ProvisioningException(ProvisionErrorCode.ATTEMPTS_EXCEEDED, "Job bị nhận quá số lần cho phép.");
			}
			if (tenant.getStatus() != TenantStatus.PROVISIONING) {
				throw new ProvisioningException(ProvisionErrorCode.TENANT_STATE_CHANGED, "Tenant không còn ở PROVISIONING.");
			}
			schemaVersion = provisioner.provision(tenant.getId(), tenant.getSchemaName());
		}
		catch (ProvisioningException ex) {
			fail(job, tenant, ex.getErrorCode(), ex);
			return;
		}
		catch (RuntimeException ex) {
			fail(job, tenant, ProvisionErrorCode.UNEXPECTED, ex);
			return;
		}
		if (store.markSucceeded(job, schemaVersion)) {
			log.info("Đã tạo xong schema, tenant {} chuyển ACTIVE", tenant.getId());
		}
		else {
			log.warn("Schema đã sẵn sàng nhưng tenant {} không còn ở PROVISIONING; không chuyển ACTIVE", tenant.getId());
		}
	}

	private void fail(ProvisionJob job, Tenant tenant, ProvisionErrorCode code, Exception cause) {
		// Chi tiết (có thể chứa SQL) chỉ ở log nội bộ; DB và API chỉ có mã cố định.
		log.error("Tạo schema thất bại cho tenant {} (job {}): {}", tenant.getId(), job.getId(), code, cause);
		store.markFailed(job, code);
	}

}
