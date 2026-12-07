package com.classos.management.payment;

import java.util.UUID;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.classos.common.qr.QrSvg;
import com.classos.identity.access.Permission;
import com.classos.management.shared.CurrentAccess;
import com.classos.security.RequireTenantPermission;

@RestController
@RequestMapping("/api/v1/tenants/{tenantId}/invoices/{id}")
@Profile("!migrate-platform")
@ConditionalOnProperty(prefix = "classos.tenancy", name = "enabled", havingValue = "true", matchIfMissing = true)
public class PaymentQrController {

	private final PaymentQrService service;

	PaymentQrController(PaymentQrService service) {
		this.service = service;
	}

	@GetMapping("/payment-qr")
	@RequireTenantPermission(Permission.PAYMENT_READ)
	public PaymentQrResponse paymentQr(@PathVariable("tenantId") UUID tenantId, @PathVariable("id") UUID id) {
		return service.forInvoice(CurrentAccess.get(), id);
	}

	@GetMapping(value = "/payment-qr.svg", produces = "image/svg+xml")
	@RequireTenantPermission(Permission.PAYMENT_READ)
	public ResponseEntity<byte[]> paymentQrImage(@PathVariable("tenantId") UUID tenantId, @PathVariable("id") UUID id) {
		return ResponseEntity.ok().contentType(MediaType.parseMediaType("image/svg+xml")).header(HttpHeaders.CACHE_CONTROL, "no-store")
				.body(QrSvg.render(service.forInvoice(CurrentAccess.get(), id).payload()));
	}

}
