package com.classos.platform.tenant;

import java.util.UUID;
import java.util.function.Consumer;

import org.springframework.context.annotation.Profile;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import com.classos.tenancy.registry.TenantMapper;
import com.classos.common.error.ApiException;
import com.classos.common.error.ErrorCode;

/**
 * Tạo tổ chức mới (chỉ qua Admin API). Sinh {@code schema_name} ngẫu nhiên ở server; nếu trùng (cực hiếm) thì sinh lại.
 * Cố ý KHÔNG có {@code @Transactional}: mỗi lần thử chạy trong transaction riêng của {@link TenantRegistrar}.
 * Tạo xong tổ chức ở trạng thái PROVISIONING; việc tạo schema thật và chuyển ACTIVE là TASK-010.
 */
@Service
@Profile("!migrate-platform")
public class TenantRegistrationService {

	static final int MAX_SCHEMA_NAME_ATTEMPTS = 5;

	private final TenantRegistrar registrar;
	private final TenantService tenantService;
	private final TenantMapper tenantMapper;

	TenantRegistrationService(TenantRegistrar registrar, TenantService tenantService, TenantMapper tenantMapper) {
		this.registrar = registrar;
		this.tenantService = tenantService;
		this.tenantMapper = tenantMapper;
	}

	public TenantDetailResponse create(CreateTenantRequest request) {
		return create(request, id -> {
		});
	}

	/** {@code afterRegistered} chạy trong cùng transaction với việc tạo tổ chức: nó lỗi thì không có tổ chức nào được tạo. */
	TenantDetailResponse create(CreateTenantRequest request, Consumer<UUID> afterRegistered) {
		String slug = SlugPolicy.normalizeAndValidate(request.slug());
		String name = request.name().trim();
		if (name.isEmpty()) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "Tên tổ chức không được để trống.");
		}
		for (int attempt = 1; attempt <= MAX_SCHEMA_NAME_ATTEMPTS; attempt++) {
			try {
				UUID id = registrar.register(slug, name, request.ownerIdentifier(), request.ownerDisplayName(),
						request.useExistingAccount(), SchemaNameGenerator.next(), afterRegistered);
				return tenantService.getDetail(id);
			}
			catch (DuplicateKeyException ex) {
				// Trùng slug (do người dùng chọn) hay trùng schema_name (do server sinh)? Chỉ slug mới là lỗi của người gọi.
				if (tenantMapper.findBySlug(slug).isPresent()) {
					throw new ApiException(ErrorCode.SLUG_UNAVAILABLE, "Slug đã được sử dụng.");
				}
			}
		}
		throw new IllegalStateException("Không sinh được tên schema duy nhất sau " + MAX_SCHEMA_NAME_ATTEMPTS + " lần thử.");
	}

}
