package com.classos.support;

import java.sql.SQLException;
import java.util.UUID;

/** Dựng dữ liệu tenant/quyền cho test bằng role migration (runtime không được phép tạo trực tiếp theo cách này). */
public final class RbacFixtures {

	private RbacFixtures() {
	}

	/**
	 * Tạo tenant với trạng thái cho trước; tên schema ngẫu nhiên đúng định dạng tn + 6 ký tự. Không có schema thật, nhưng tenant
	 * ACTIVE/SUSPENDED được ghi là database đúng phiên bản như ngoài thực tế.
	 */
	public static UUID createTenant(String slug, String status) throws SQLException {
		UUID id = UUID.randomUUID();
		String schemaName = "tn" + UUID.randomUUID().toString().replace("-", "").substring(0, 6);
		TestPostgres.execute("INSERT INTO platform.tenants (id, slug, name, schema_name, status) VALUES (?, ?, ?, ?, ?)",
				id, slug, slug, schemaName, status);
		if (status.equals("ACTIVE") || status.equals("SUSPENDED")) {
			TestPostgres.execute("INSERT INTO platform.tenant_schema_states (tenant_id, version, checked_at) VALUES (?, ?, now())",
					id, ProvisioningTestSupport.latestTenantVersion());
		}
		return id;
	}

	public static void grantPlatformAdmin(UUID userId) throws SQLException {
		TestPostgres.execute("INSERT INTO platform.user_platform_roles (user_id, role_code) VALUES (?, 'PLATFORM_ADMIN')", userId);
	}

}
