package com.classos.platform.subscription;

import java.util.List;
import java.util.UUID;

import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.classos.common.web.PageResponse;
import com.classos.identity.access.Permission;
import com.classos.platform.subscription.SubscriptionResponses.PlanResponse;
import com.classos.platform.subscription.SubscriptionResponses.SubscriptionOverviewItem;
import com.classos.platform.subscription.SubscriptionResponses.SubscriptionView;
import com.classos.security.RequirePlatformPermission;

import jakarta.validation.Valid;

/** Gói dịch vụ và thuê bao: chỉ PLATFORM_ADMIN. Chỉ trả siêu dữ liệu thuê bao, không có dữ liệu học viên (SEC-006). */
@RestController
@RequestMapping("/api/v1/platform")
@Profile("!migrate-platform")
public class SubscriptionAdminController {

	private final SubscriptionService service;

	SubscriptionAdminController(SubscriptionService service) {
		this.service = service;
	}

	@GetMapping("/plans")
	@RequirePlatformPermission(Permission.PLATFORM_TENANT_READ)
	public List<PlanResponse> plans() {
		return service.plans();
	}

	@GetMapping("/subscriptions")
	@RequirePlatformPermission(Permission.PLATFORM_TENANT_READ)
	public PageResponse<SubscriptionOverviewItem> overview(@RequestParam(name = "state", required = false) SubscriptionFilter state,
			@RequestParam(name = "page", defaultValue = "0") int page,
			@RequestParam(name = "size", defaultValue = "20") int size) {
		return service.overview(state, page, size);
	}

	@GetMapping("/subscriptions.csv")
	@RequirePlatformPermission(Permission.PLATFORM_TENANT_READ)
	public ResponseEntity<byte[]> export(@RequestParam(name = "state", required = false) SubscriptionFilter state) {
		return service.export(state).toResponse();
	}

	@GetMapping("/tenants/{id}/subscription")
	@RequirePlatformPermission(Permission.PLATFORM_TENANT_READ)
	public SubscriptionView get(@PathVariable("id") UUID id) {
		return service.view(id);
	}

	@PutMapping("/tenants/{id}/subscription")
	@RequirePlatformPermission(Permission.PLATFORM_SUBSCRIPTION_MANAGE)
	public SubscriptionView set(@PathVariable("id") UUID id, @Valid @RequestBody SubscriptionRequest request) {
		return service.set(id, request);
	}

	@PostMapping("/tenants/{id}/subscription/cancel")
	@RequirePlatformPermission(Permission.PLATFORM_SUBSCRIPTION_MANAGE)
	public SubscriptionView cancel(@PathVariable("id") UUID id) {
		return service.cancel(id);
	}

}
