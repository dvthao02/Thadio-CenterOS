package com.classos.management.settings;

import java.util.UUID;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.classos.identity.access.Permission;
import com.classos.management.shared.CurrentAccess;
import com.classos.security.RequireTenantPermission;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/tenants/{tenantId}/settings/bank-account")
@Profile("!migrate-platform")
@ConditionalOnProperty(prefix = "classos.tenancy", name = "enabled", havingValue = "true", matchIfMissing = true)
public class BankAccountController {

	private final BankAccountService service;

	BankAccountController(BankAccountService service) {
		this.service = service;
	}

	@GetMapping
	@RequireTenantPermission(Permission.PAYMENT_READ)
	public BankAccountResponse get(@PathVariable("tenantId") UUID tenantId) {
		return service.get(CurrentAccess.get());
	}

	@PutMapping
	@RequireTenantPermission(Permission.SETTINGS_MANAGE)
	public BankAccountResponse save(@PathVariable("tenantId") UUID tenantId, @Valid @RequestBody BankAccountRequest request) {
		return service.save(CurrentAccess.get(), request);
	}

}
