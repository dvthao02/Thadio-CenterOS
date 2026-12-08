package com.classos.platform.subscription;

import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.classos.identity.access.Permission;
import com.classos.platform.subscription.SubscriptionResponses.PlanResponse;
import com.classos.platform.subscription.SubscriptionResponses.SettingsResponse;
import com.classos.security.RequirePlatformPermission;

import jakarta.validation.Valid;

/** Cài đặt gói và dùng thử. Đọc cần quyền xem trung tâm, sửa cần {@code platform.settings.manage}. */
@RestController
@RequestMapping("/api/v1/platform")
@Profile("!migrate-platform")
public class PlanSettingsController {

	private final PlanSettingsService service;

	PlanSettingsController(PlanSettingsService service) {
		this.service = service;
	}

	@GetMapping("/settings")
	@RequirePlatformPermission(Permission.PLATFORM_TENANT_READ)
	public SettingsResponse settings() {
		return service.settings();
	}

	@PutMapping("/settings/bank-account")
	@RequirePlatformPermission(Permission.PLATFORM_SETTINGS_MANAGE)
	public SettingsResponse updateBankAccount(@Valid @RequestBody PlanSettingsRequests.UpdateBankAccount request) {
		return service.updateBankAccount(request);
	}

	@PutMapping("/settings")
	@RequirePlatformPermission(Permission.PLATFORM_SETTINGS_MANAGE)
	public SettingsResponse updateSettings(@Valid @RequestBody PlanSettingsRequests.UpdateSettings request) {
		return service.updateSettings(request);
	}

	@PostMapping("/plans")
	@RequirePlatformPermission(Permission.PLATFORM_SETTINGS_MANAGE)
	public ResponseEntity<PlanResponse> createPlan(@Valid @RequestBody PlanSettingsRequests.CreatePlan request) {
		return ResponseEntity.status(HttpStatus.CREATED).body(service.createPlan(request));
	}

	@PutMapping("/plans/{code}")
	@RequirePlatformPermission(Permission.PLATFORM_SETTINGS_MANAGE)
	public PlanResponse updatePlan(@PathVariable("code") String code, @Valid @RequestBody PlanSettingsRequests.UpdatePlan request) {
		return service.updatePlan(code, request);
	}

}
