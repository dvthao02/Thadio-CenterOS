package com.classos.platform.provisioning;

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
 * Áp migration tenant mới cho các tổ chức ACTIVE, lần lượt từng tổ chức (không song song: giới hạn tác động khi có lỗi).
 * Một tổ chức lỗi không dừng các tổ chức khác; kết quả trả về để người vận hành quyết định. Mã lỗi chi tiết chỉ ở log nội bộ.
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

	TenantMigrationService(TenantMapper tenantMapper, TenantSchemaProvisioner provisioner) {
		this.tenantMapper = tenantMapper;
		this.provisioner = provisioner;
	}

	public Report migrateAllActive() {
		List<UUID> succeeded = new ArrayList<>();
		List<UUID> failed = new ArrayList<>();
		long offset = 0;
		List<Tenant> page;
		do {
			page = tenantMapper.list(TenantStatus.ACTIVE, PAGE_SIZE, offset);
			for (Tenant tenant : page) {
				try {
					provisioner.migrateExisting(tenant.getId(), tenant.getSchemaName());
					succeeded.add(tenant.getId());
					log.info("Migration tenant thành công: {}", tenant.getId());
				}
				catch (RuntimeException ex) {
					failed.add(tenant.getId());
					log.error("Migration tenant THẤT BẠI: {} (cần xử lý trước khi bản ứng dụng mới phục vụ tổ chức này)", tenant.getId(), ex);
				}
			}
			offset += PAGE_SIZE;
		} while (page.size() == PAGE_SIZE);
		log.info("Migration tenant xong: {} thành công, {} thất bại", succeeded.size(), failed.size());
		return new Report(List.copyOf(succeeded), List.copyOf(failed));
	}

}
