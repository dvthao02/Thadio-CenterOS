package com.classos.management.dataimport;

import java.util.UUID;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.classos.identity.access.Permission;
import com.classos.management.shared.CurrentAccess;
import com.classos.security.RequireTenantPermission;

/**
 * Nhập học viên hàng loạt từ CSV. Thân yêu cầu là chính nội dung tệp ({@code text/csv}, UTF-8), không phải multipart, để frontend gửi
 * {@code file.text()} trực tiếp và dùng lại cùng cơ chế CSRF/cookie.
 */
@RestController
@RequestMapping("/api/v1/tenants/{tenantId}/imports/students")
@Profile("!migrate-platform")
@ConditionalOnProperty(prefix = "classos.tenancy", name = "enabled", havingValue = "true", matchIfMissing = true)
public class StudentImportController {

	private static final MediaType CSV = MediaType.parseMediaType("text/csv;charset=UTF-8");

	private final StudentImportService service;

	StudentImportController(StudentImportService service) {
		this.service = service;
	}

	@GetMapping("/template.csv")
	@RequireTenantPermission(Permission.STUDENT_CREATE)
	public ResponseEntity<byte[]> template(@PathVariable("tenantId") UUID tenantId) {
		return ResponseEntity.ok().contentType(CSV)
				.header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename("mau-nhap-hoc-vien.csv").build().toString())
				.header(HttpHeaders.CACHE_CONTROL, "no-store").body(service.template());
	}

	@PostMapping(value = "/preview", consumes = { "text/csv", "text/plain", "application/octet-stream" })
	@RequireTenantPermission(Permission.STUDENT_CREATE)
	public StudentImportResponse preview(@PathVariable("tenantId") UUID tenantId, @RequestBody byte[] content) {
		return service.preview(CurrentAccess.get(), content);
	}

	@PostMapping(consumes = { "text/csv", "text/plain", "application/octet-stream" })
	@RequireTenantPermission(Permission.STUDENT_CREATE)
	public StudentImportResponse commit(@PathVariable("tenantId") UUID tenantId, @RequestParam(name = "skipInvalid", defaultValue = "false") boolean skipInvalid,
			@RequestBody byte[] content) {
		return service.commit(CurrentAccess.get(), content, skipInvalid);
	}

}
