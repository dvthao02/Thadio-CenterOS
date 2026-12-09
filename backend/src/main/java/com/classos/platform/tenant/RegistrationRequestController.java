package com.classos.platform.tenant;

import java.util.UUID;

import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.classos.common.web.PageResponse;
import com.classos.identity.access.Permission;
import com.classos.security.RequirePlatformPermission;

import jakarta.validation.Valid;

/** Gửi đăng ký là công khai (CSRF + giới hạn theo IP, mở trong SecurityConfig); xem và duyệt cần quyền platform. */
@RestController
@RequestMapping("/api/v1")
@Profile("!migrate-platform")
public class RegistrationRequestController {

	private final RegistrationRequestService service;

	RegistrationRequestController(RegistrationRequestService service) {
		this.service = service;
	}

	/** Không trả mã hay trạng thái: người ngoài không dò được số nào đã đăng ký. */
	@PostMapping("/auth/registration-requests")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void submit(@Valid @RequestBody RegistrationPayloads.Submit request) {
		service.submit(request);
	}

	@GetMapping("/platform/registration-requests")
	@RequirePlatformPermission(Permission.PLATFORM_TENANT_READ)
	public PageResponse<RegistrationPayloads.Item> list(@RequestParam(name = "status", defaultValue = "PENDING") String status,
			@RequestParam(name = "page", defaultValue = "0") int page,
			@RequestParam(name = "size", defaultValue = "20") int size) {
		return service.list(status, page, size);
	}

	@PostMapping("/platform/registration-requests/{id}/approve")
	@ResponseStatus(HttpStatus.CREATED)
	@RequirePlatformPermission(Permission.PLATFORM_TENANT_MANAGE)
	public TenantDetailResponse approve(@PathVariable("id") UUID id, @Valid @RequestBody CreateTenantRequest request) {
		return service.approve(id, request);
	}

	@PostMapping("/platform/registration-requests/{id}/reject")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	@RequirePlatformPermission(Permission.PLATFORM_TENANT_MANAGE)
	public void reject(@PathVariable("id") UUID id, @Valid @RequestBody RegistrationPayloads.Reject request) {
		service.reject(id, request.reason());
	}

}
