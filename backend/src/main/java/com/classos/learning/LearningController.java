package com.classos.learning;

import java.time.LocalDate;
import java.util.UUID;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;

import com.classos.identity.access.AccessContext;
import com.classos.identity.access.Permission;
import com.classos.learning.LearningResponses.AttendanceResponse;
import com.classos.learning.LearningResponses.ChildrenResponse;
import com.classos.learning.LearningResponses.InvoiceDetail;
import com.classos.learning.LearningResponses.InvoiceList;
import com.classos.learning.LearningResponses.PaymentList;
import com.classos.learning.LearningResponses.PaymentQr;
import com.classos.common.qr.QrSvg;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import com.classos.learning.LearningResponses.ScheduleResponse;
import com.classos.security.RequireTenantPermission;
import com.classos.tenancy.TenantScoped;

/** Learning Portal: chỉ người giám hộ có {@code parent.read}; mọi dữ liệu lọc theo tài khoản đang đăng nhập, không theo tham số client. */
@RestController
@RequestMapping("/api/v1/tenants/{tenantId}/learning")
@Profile("!migrate-platform")
@ConditionalOnProperty(prefix = "classos.tenancy", name = "enabled", havingValue = "true", matchIfMissing = true)
public class LearningController {

	private final LearningService service;

	LearningController(LearningService service) {
		this.service = service;
	}

	@GetMapping("/children")
	@RequireTenantPermission(Permission.PARENT_READ)
	public ChildrenResponse children(@PathVariable("tenantId") UUID tenantId) {
		return service.children(userId());
	}

	@GetMapping("/children/{studentId}/schedule")
	@RequireTenantPermission(Permission.PARENT_READ)
	public ScheduleResponse schedule(@PathVariable("tenantId") UUID tenantId, @PathVariable("studentId") UUID studentId,
			@RequestParam(name = "from", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
			@RequestParam(name = "to", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
		return service.schedule(userId(), studentId, from, to);
	}

	@GetMapping("/children/{studentId}/attendance")
	@RequireTenantPermission(Permission.PARENT_READ)
	public AttendanceResponse attendance(@PathVariable("tenantId") UUID tenantId, @PathVariable("studentId") UUID studentId,
			@RequestParam(name = "from", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
			@RequestParam(name = "to", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
		return service.attendance(userId(), studentId, from, to);
	}

	@GetMapping("/children/{studentId}/invoices")
	@RequireTenantPermission(Permission.PARENT_READ)
	public InvoiceList invoices(@PathVariable("tenantId") UUID tenantId, @PathVariable("studentId") UUID studentId) {
		return service.invoices(userId(), studentId);
	}

	@GetMapping("/children/{studentId}/invoices/{invoiceId}")
	@RequireTenantPermission(Permission.PARENT_READ)
	public InvoiceDetail invoice(@PathVariable("tenantId") UUID tenantId, @PathVariable("studentId") UUID studentId,
			@PathVariable("invoiceId") UUID invoiceId) {
		return service.invoice(userId(), studentId, invoiceId);
	}

	@GetMapping("/children/{studentId}/invoices/{invoiceId}/payment-qr")
	@RequireTenantPermission(Permission.PARENT_READ)
	public PaymentQr paymentQr(@PathVariable("tenantId") UUID tenantId, @PathVariable("studentId") UUID studentId,
			@PathVariable("invoiceId") UUID invoiceId) {
		return service.paymentQr(userId(), studentId, invoiceId);
	}

	@GetMapping(value = "/children/{studentId}/invoices/{invoiceId}/payment-qr.svg", produces = "image/svg+xml")
	@RequireTenantPermission(Permission.PARENT_READ)
	public ResponseEntity<byte[]> paymentQrImage(@PathVariable("tenantId") UUID tenantId, @PathVariable("studentId") UUID studentId,
			@PathVariable("invoiceId") UUID invoiceId) {
		return ResponseEntity.ok().contentType(MediaType.parseMediaType("image/svg+xml")).header(HttpHeaders.CACHE_CONTROL, "no-store")
				.body(QrSvg.render(service.paymentQr(userId(), studentId, invoiceId).payload()));
	}

	@GetMapping("/children/{studentId}/payments")
	@RequireTenantPermission(Permission.PARENT_READ)
	public PaymentList payments(@PathVariable("tenantId") UUID tenantId, @PathVariable("studentId") UUID studentId) {
		return service.payments(userId(), studentId);
	}

	/** Phải đọc trong thân handler (xem {@code CurrentAccess} của management); thiếu context nghĩa là handler chưa được bảo vệ: đóng cửa. */
	private static UUID userId() {
		Object value = RequestContextHolder.currentRequestAttributes().getAttribute(TenantScoped.REQUEST_ATTRIBUTE, RequestAttributes.SCOPE_REQUEST);
		if (value instanceof AccessContext access) {
			return access.userId();
		}
		throw new IllegalStateException("Không có AccessContext: handler thiếu @RequireTenantPermission");
	}

}
