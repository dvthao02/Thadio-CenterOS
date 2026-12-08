package com.classos.platform.tenant;

import java.util.UUID;

import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.classos.tenancy.registry.TenantStatus;
import com.classos.common.web.PageResponse;
import com.classos.identity.access.Permission;
import com.classos.security.RequirePlatformPermission;

import jakarta.validation.Valid;

/**
 * Admin API quản lý tổ chức (tenant), chỉ dành cho PLATFORM_ADMIN. Handler phải {@code public} để kiểm quyền
 * bằng annotation có hiệu lực (xem AuthorizationCoverageIT).
 */
@RestController
@RequestMapping("/api/v1/platform/tenants")
@Profile("!migrate-platform")
public class TenantAdminController {

	private final TenantService tenantService;
	private final TenantRegistrationService registrationService;

	TenantAdminController(TenantService tenantService, TenantRegistrationService registrationService) {
		this.tenantService = tenantService;
		this.registrationService = registrationService;
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	@RequirePlatformPermission(Permission.PLATFORM_TENANT_MANAGE)
	public TenantDetailResponse create(@Valid @RequestBody CreateTenantRequest request) {
		return registrationService.create(request);
	}

	@GetMapping
	@RequirePlatformPermission(Permission.PLATFORM_TENANT_READ)
	public PageResponse<TenantListItem> list(@RequestParam(name = "status", required = false) TenantStatus status,
			@RequestParam(name = "q", required = false) String query,
			@RequestParam(name = "sort", defaultValue = "NEWEST") TenantSort sort,
			@RequestParam(name = "page", defaultValue = "0") int page,
			@RequestParam(name = "size", defaultValue = "20") int size) {
		return tenantService.listTenants(status, query, sort, page, size);
	}

	@GetMapping("/{id}")
	@RequirePlatformPermission(Permission.PLATFORM_TENANT_READ)
	public TenantDetailResponse get(@PathVariable("id") UUID id) {
		return tenantService.getDetail(id);
	}

	@PatchMapping("/{id}")
	@RequirePlatformPermission(Permission.PLATFORM_TENANT_MANAGE)
	public TenantDetailResponse update(@PathVariable("id") UUID id, @Valid @RequestBody UpdateTenantRequest request) {
		return tenantService.updateProfile(id, request);
	}

	/** Thử lại việc tạo schema khi tổ chức đã FAILED. Không cần nội dung yêu cầu. */
	@PostMapping("/{id}/retry-provision")
	@RequirePlatformPermission(Permission.PLATFORM_TENANT_MANAGE)
	public TenantDetailResponse retryProvision(@PathVariable("id") UUID id) {
		return tenantService.retryProvisioning(id);
	}

	@PostMapping("/{id}/suspend")
	@RequirePlatformPermission(Permission.PLATFORM_TENANT_MANAGE)
	public TenantDetailResponse suspend(@PathVariable("id") UUID id, @Valid @RequestBody ChangeTenantStatusRequest request) {
		return tenantService.changeStatus(id, TenantAction.SUSPEND, request.reason());
	}

	@PostMapping("/{id}/reactivate")
	@RequirePlatformPermission(Permission.PLATFORM_TENANT_MANAGE)
	public TenantDetailResponse reactivate(@PathVariable("id") UUID id, @Valid @RequestBody ChangeTenantStatusRequest request) {
		return tenantService.changeStatus(id, TenantAction.REACTIVATE, request.reason());
	}

	@PostMapping("/{id}/archive")
	@RequirePlatformPermission(Permission.PLATFORM_TENANT_MANAGE)
	public TenantDetailResponse archive(@PathVariable("id") UUID id, @Valid @RequestBody ChangeTenantStatusRequest request) {
		return tenantService.changeStatus(id, TenantAction.ARCHIVE, request.reason());
	}

}
