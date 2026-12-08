package com.classos.management.settings;

import java.util.UUID;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;

import com.classos.management.shared.RecordStatus;
import com.classos.management.student.StudentMapper;
import com.classos.tenancy.TenantExecutor;
import com.classos.tenancy.TenantUsage;

@Service
@Profile("!migrate-platform")
@ConditionalOnProperty(prefix = "classos.tenancy", name = "enabled", havingValue = "true", matchIfMissing = true)
class TenantUsageProvider implements TenantUsage {

	private final TenantExecutor tenants;
	private final StudentMapper students;

	TenantUsageProvider(TenantExecutor tenants, StudentMapper students) {
		this.tenants = tenants;
		this.students = students;
	}

	@Override
	public long activeStudents(UUID tenantId) {
		return tenants.inTransaction(tenantId, true, () -> students.count(RecordStatus.ACTIVE, null, null));
	}

}
