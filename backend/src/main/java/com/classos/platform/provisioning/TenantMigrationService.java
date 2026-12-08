package com.classos.platform.provisioning;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import com.classos.tenancy.registry.Tenant;
import com.classos.tenancy.registry.TenantMapper;
import com.classos.tenancy.registry.TenantStatus;

/**
 * Áp migration tenant mới cho các tổ chức ACTIVE và SUSPENDED, lần lượt từng tổ chức (không song song: giới hạn tác động khi có lỗi).
 * Tổ chức tạm khóa cũng được cập nhật để có thể mở lại. Một tổ chức lỗi không dừng các tổ chức khác; kết quả được ghi vào
 * {@code platform.tenant_schema_states} và trả về cho người vận hành. Thông điệp lỗi chi tiết chỉ ở log nội bộ.
 */
@Service
@ConditionalOnProperty(prefix = "classos.provisioning", name = "enabled", havingValue = "true")
public class TenantMigrationService {

	private static final Logger log = LoggerFactory.getLogger(TenantMigrationService.class);
	private static final int PAGE_SIZE = 100;

	public record Report(List<UUID> succeeded, List<UUID> failed) {
		public boolean isSuccessful() {
			return failed.isEmpty();
		}
	}

	private final TenantMapper tenantMapper;
	private final TenantSchemaProvisioner provisioner;
	private final SchemaStateMapper schemaStates;
	private final Clock clock;

	TenantMigrationService(TenantMapper tenantMapper, TenantSchemaProvisioner provisioner, SchemaStateMapper schemaStates,
			Clock clock) {
		this.tenantMapper = tenantMapper;
		this.provisioner = provisioner;
		this.schemaStates = schemaStates;
		this.clock = clock;
	}

	public Report migrateAll() {
		List<UUID> succeeded = new ArrayList<>();
		List<UUID> failed = new ArrayList<>();
		for (Tenant tenant : tenantsWithSchema()) {
			try {
				String version = provisioner.migrateExisting(tenant.getId(), tenant.getSchemaName());
				schemaStates.recordMigrated(tenant.getId(), version, OffsetDateTime.now(clock));
				succeeded.add(tenant.getId());
				log.info("Migration tenant thành công: {}", tenant.getId());
			}
			catch (RuntimeException ex) {
				failed.add(tenant.getId());
				log.error("Migration tenant THẤT BẠI: {} (cần xử lý trước khi bản ứng dụng mới phục vụ tổ chức này)", tenant.getId(), ex);
				recordFailure(tenant.getId(), ex);
			}
		}
		log.info("Migration tenant xong: {} thành công, {} thất bại", succeeded.size(), failed.size());
		return new Report(List.copyOf(succeeded), List.copyOf(failed));
	}

	/** Đọc (không sửa) phiên bản schema của từng tổ chức và ghi lại; worker gọi khi khởi động. */
	public void recordCurrentVersions() {
		for (Tenant tenant : tenantsWithSchema()) {
			try {
				String version = provisioner.currentVersion(tenant.getSchemaName());
				schemaStates.recordSeen(tenant.getId(), version, OffsetDateTime.now(clock));
			}
			catch (RuntimeException ex) {
				log.warn("Không đọc được phiên bản schema của tenant {}", tenant.getId(), ex);
				recordFailure(tenant.getId(), ex);
			}
		}
	}

	private void recordFailure(UUID tenantId, RuntimeException cause) {
		ProvisionErrorCode code = cause instanceof ProvisioningException failure ? failure.getErrorCode() : ProvisionErrorCode.UNEXPECTED;
		try {
			schemaStates.recordFailed(tenantId, code, OffsetDateTime.now(clock));
		}
		catch (RuntimeException ex) {
			log.error("Không ghi được trạng thái schema của tenant {}", tenantId, ex);
		}
	}

	private List<Tenant> tenantsWithSchema() {
		List<Tenant> tenants = new ArrayList<>();
		for (TenantStatus status : List.of(TenantStatus.ACTIVE, TenantStatus.SUSPENDED)) {
			long offset = 0;
			List<Tenant> page;
			do {
				page = tenantMapper.list(status, PAGE_SIZE, offset);
				tenants.addAll(page);
				offset += PAGE_SIZE;
			} while (page.size() == PAGE_SIZE);
		}
		return tenants;
	}

}
