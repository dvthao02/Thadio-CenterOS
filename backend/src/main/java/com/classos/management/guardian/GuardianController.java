package com.classos.management.guardian;

import java.util.UUID;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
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

import com.classos.common.web.PageResponse;
import com.classos.identity.access.Permission;
import com.classos.management.shared.CurrentAccess;
import com.classos.management.shared.RecordStatus;
import com.classos.security.RequireTenantPermission;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/tenants/{tenantId}/guardians")
@Profile("!migrate-platform")
@ConditionalOnProperty(prefix = "classos.tenancy", name = "enabled", havingValue = "true", matchIfMissing = true)
public class GuardianController {

	private final GuardianService service;
	private final GuardianAccountService accountService;

	GuardianController(GuardianService service, GuardianAccountService accountService) {
		this.service = service;
		this.accountService = accountService;
	}

	@GetMapping
	@RequireTenantPermission(Permission.GUARDIAN_MANAGE)
	public PageResponse<GuardianResponse> list(@PathVariable("tenantId") UUID tenantId,
			@RequestParam(name = "status", required = false) RecordStatus status,
			@RequestParam(name = "q", required = false) String query,
			@RequestParam(name = "page", defaultValue = "0") int page,
			@RequestParam(name = "size", defaultValue = "20") int size) {
		return service.list(CurrentAccess.get(), status, query, page, size);
	}

	@GetMapping("/{id}")
	@RequireTenantPermission(Permission.GUARDIAN_MANAGE)
	public GuardianResponse get(@PathVariable("tenantId") UUID tenantId, @PathVariable("id") UUID id) {
		return service.get(CurrentAccess.get(), id);
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	@RequireTenantPermission(Permission.GUARDIAN_MANAGE)
	public GuardianResponse create(@PathVariable("tenantId") UUID tenantId, @Valid @RequestBody CreateGuardianRequest request) {
		return service.create(request);
	}

	@PatchMapping("/{id}")
	@RequireTenantPermission(Permission.GUARDIAN_MANAGE)
	public GuardianResponse update(@PathVariable("tenantId") UUID tenantId, @PathVariable("id") UUID id,
			@Valid @RequestBody UpdateGuardianRequest request) {
		return service.update(CurrentAccess.get(), id, request);
	}

	@PostMapping("/{id}/archive")
	@RequireTenantPermission(Permission.GUARDIAN_MANAGE)
	public GuardianResponse archive(@PathVariable("tenantId") UUID tenantId, @PathVariable("id") UUID id) {
		return service.archive(CurrentAccess.get(), id);
	}

	@PostMapping("/{id}/restore")
	@RequireTenantPermission(Permission.GUARDIAN_MANAGE)
	public GuardianResponse restore(@PathVariable("tenantId") UUID tenantId, @PathVariable("id") UUID id) {
		return service.restore(CurrentAccess.get(), id);
	}


	/** Tình trạng tài khoản Learning Portal của người giám hộ. */
	@GetMapping("/{id}/account")
	@RequireTenantPermission(Permission.GUARDIAN_MANAGE)
	public GuardianAccountResponse account(@PathVariable("tenantId") UUID tenantId, @PathVariable("id") UUID id) {
		return accountService.get(CurrentAccess.get(), id);
	}

	/** Cấp quyền đăng nhập Learning Portal (tạo tài khoản nếu cần). */
	@PostMapping("/{id}/account")
	@ResponseStatus(HttpStatus.CREATED)
	@RequireTenantPermission(Permission.GUARDIAN_MANAGE)
	public GuardianAccountResponse grantAccount(@PathVariable("tenantId") UUID tenantId, @PathVariable("id") UUID id,
			@Valid @RequestBody GuardianAccountRequest request) {
		return accountService.grant(CurrentAccess.get(), tenantId, id, request);
	}

	/** Thu hồi quyền đăng nhập: cắt quyền xem dữ liệu của con ngay lập tức. */
	@PostMapping("/{id}/account/revoke")
	@RequireTenantPermission(Permission.GUARDIAN_MANAGE)
	public GuardianAccountResponse revokeAccount(@PathVariable("tenantId") UUID tenantId, @PathVariable("id") UUID id) {
		return accountService.revoke(CurrentAccess.get(), tenantId, id);
	}

}
