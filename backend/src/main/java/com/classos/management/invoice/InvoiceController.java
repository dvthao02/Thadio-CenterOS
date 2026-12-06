package com.classos.management.invoice;

import java.util.UUID;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.classos.common.web.PageResponse;
import com.classos.identity.access.Permission;
import com.classos.management.shared.CurrentAccess;
import com.classos.security.RequireTenantPermission;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/tenants/{tenantId}/invoices")
@Profile("!migrate-platform")
@ConditionalOnProperty(prefix = "classos.tenancy", name = "enabled", havingValue = "true", matchIfMissing = true)
public class InvoiceController {

	private final InvoiceService service;

	InvoiceController(InvoiceService service) {
		this.service = service;
	}

	@GetMapping
	@RequireTenantPermission(Permission.TUITION_READ)
	public PageResponse<InvoiceSummaryResponse> list(@PathVariable("tenantId") UUID tenantId,
			@RequestParam(name = "studentId", required = false) UUID studentId,
			@RequestParam(name = "period", required = false) String period,
			@RequestParam(name = "status", required = false) InvoiceStatus status,
			@RequestParam(name = "page", defaultValue = "0") int page,
			@RequestParam(name = "size", defaultValue = "20") int size) {
		return service.list(CurrentAccess.get(), studentId, period, status, page, size);
	}

	@GetMapping("/{id}")
	@RequireTenantPermission(Permission.TUITION_READ)
	public InvoiceResponse get(@PathVariable("tenantId") UUID tenantId, @PathVariable("id") UUID id) {
		return service.get(CurrentAccess.get(), id);
	}

	/** 201 khi tạo nháp mới, 200 khi tính lại nháp đã có (idempotent). */
	@PostMapping("/drafts")
	@RequireTenantPermission(Permission.TUITION_MANAGE)
	public ResponseEntity<InvoiceResponse> createDraft(@PathVariable("tenantId") UUID tenantId, @Valid @RequestBody CreateInvoiceDraftRequest request) {
		InvoiceService.DraftResult result = service.createOrRefresh(CurrentAccess.get(), request);
		return ResponseEntity.status(result.created() ? HttpStatus.CREATED : HttpStatus.OK).body(result.invoice());
	}

	@PostMapping("/drafts/batch")
	@RequireTenantPermission(Permission.TUITION_MANAGE)
	public BatchInvoiceDraftResponse createBatch(@PathVariable("tenantId") UUID tenantId, @Valid @RequestBody BatchInvoiceDraftRequest request) {
		return service.createBatch(CurrentAccess.get(), request);
	}

	@PostMapping("/{id}/discard")
	@RequireTenantPermission(Permission.TUITION_MANAGE)
	public InvoiceResponse discard(@PathVariable("tenantId") UUID tenantId, @PathVariable("id") UUID id,
			@Valid @RequestBody(required = false) DiscardInvoiceRequest request) {
		return service.discard(CurrentAccess.get(), id, request);
	}

}
