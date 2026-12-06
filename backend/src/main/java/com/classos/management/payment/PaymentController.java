package com.classos.management.payment;

import java.time.LocalDate;
import java.util.UUID;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.classos.common.web.PageResponse;
import com.classos.identity.access.Permission;
import com.classos.management.shared.CurrentAccess;
import com.classos.security.RequireTenantPermission;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/tenants/{tenantId}/payments")
@Profile("!migrate-platform")
@ConditionalOnProperty(prefix = "classos.tenancy", name = "enabled", havingValue = "true", matchIfMissing = true)
public class PaymentController {

	private final PaymentService service;

	PaymentController(PaymentService service) {
		this.service = service;
	}

	@GetMapping
	@RequireTenantPermission(Permission.PAYMENT_READ)
	public PageResponse<PaymentSummaryResponse> list(@PathVariable("tenantId") UUID tenantId,
			@RequestParam(name = "studentId", required = false) UUID studentId,
			@RequestParam(name = "status", required = false) PaymentStatus status,
			@RequestParam(name = "from", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
			@RequestParam(name = "to", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
			@RequestParam(name = "page", defaultValue = "0") int page,
			@RequestParam(name = "size", defaultValue = "20") int size) {
		return service.list(CurrentAccess.get(), studentId, status, from, to, page, size);
	}

	@GetMapping("/{id}")
	@RequireTenantPermission(Permission.PAYMENT_READ)
	public PaymentResponse get(@PathVariable("tenantId") UUID tenantId, @PathVariable("id") UUID id) {
		return service.get(CurrentAccess.get(), id);
	}

	/** 201 khi ghi mới, 200 khi gửi lại cùng Idempotency-Key (trả bản ghi cũ, không ghi thêm). */
	@PostMapping
	@RequireTenantPermission(Permission.PAYMENT_RECORD)
	public ResponseEntity<PaymentResponse> record(@PathVariable("tenantId") UUID tenantId,
			@RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey, @Valid @RequestBody RecordPaymentRequest request) {
		PaymentService.RecordResult result = service.record(CurrentAccess.get(), idempotencyKey, request);
		return ResponseEntity.status(result.created() ? HttpStatus.CREATED : HttpStatus.OK).body(result.payment());
	}

	@PostMapping("/{id}/void")
	@RequireTenantPermission(Permission.PAYMENT_RECORD)
	public PaymentResponse voidPayment(@PathVariable("tenantId") UUID tenantId, @PathVariable("id") UUID id, @Valid @RequestBody VoidPaymentRequest request) {
		return service.voidPayment(CurrentAccess.get(), id, request);
	}

}
