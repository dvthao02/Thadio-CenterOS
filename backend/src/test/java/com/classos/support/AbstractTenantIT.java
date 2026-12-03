package com.classos.support;

import java.sql.SQLException;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Autowired;

import com.classos.platform.identity.UserService;
import com.classos.platform.provisioning.TenantProvisioningService;
import com.classos.platform.tenant.CreateTenantRequest;
import com.classos.platform.tenant.TenantRegistrationService;

/** Nền cho test cần tenant có schema thật: tạo tổ chức + chủ rồi chạy worker để schema và dữ liệu mặc định có thật. */
public abstract class AbstractTenantIT extends AbstractIntegrationTest {

	/** UUID dùng chung cho dòng dữ liệu ở nhiều tenant: chứng minh phân biệt tenant bằng schema chứ không bằng ID. */
	public static final UUID SAME_ID = UUID.fromString("00000000-0000-7000-8000-000000000001");

	public record ProvisionedTenant(UUID id, String schema) {
	}

	@Autowired
	private TenantRegistrationService registration;

	@Autowired
	private TenantProvisioningService provisioning;

	@Autowired
	private UserService userService;

	protected ProvisionedTenant provisionTenant(String slug, String ownerEmail) throws SQLException {
		userService.createUser(ownerEmail, null, "Chủ " + slug, "mat-khau-dung-123");
		UUID id = registration.create(new CreateTenantRequest(slug, "Tổ chức " + slug, ownerEmail)).id();
		if (!provisioning.processNext()) {
			throw new IllegalStateException("Không có job tạo schema để xử lý");
		}
		return new ProvisionedTenant(id, ProvisioningTestSupport.schemaOf(id));
	}

	/** Thêm chi nhánh có ID cố định vào schema của tenant (bằng role migration, ngoài cơ chế tenant context). */
	protected static void insertBranch(ProvisionedTenant tenant, UUID id, String name) throws SQLException {
		TestPostgres.execute("INSERT INTO \"" + tenant.schema() + "\".branches (id, name) VALUES (?, ?)", id, name);
	}

}
