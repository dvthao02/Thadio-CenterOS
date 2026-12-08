package com.classos.management.student;

import java.util.UUID;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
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
import com.classos.common.qr.QrSvg;
import com.classos.management.shared.RecordStatus;
import com.classos.security.RequireTenantPermission;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/tenants/{tenantId}/students")
@Profile("!migrate-platform")
@ConditionalOnProperty(prefix = "classos.tenancy", name = "enabled", havingValue = "true", matchIfMissing = true)
public class StudentController {

	private final StudentService service;

	StudentController(StudentService service) {
		this.service = service;
	}

	@GetMapping
	@RequireTenantPermission(Permission.STUDENT_READ)
	public PageResponse<StudentResponse> list(@PathVariable("tenantId") UUID tenantId,
			@RequestParam(name = "status", required = false) RecordStatus status,
			@RequestParam(name = "q", required = false) String query,
			@RequestParam(name = "page", defaultValue = "0") int page,
			@RequestParam(name = "size", defaultValue = "20") int size) {
		return service.list(CurrentAccess.get(), status, query, page, size);
	}

	@GetMapping("/{id}")
	@RequireTenantPermission(Permission.STUDENT_READ)
	public StudentResponse get(@PathVariable("tenantId") UUID tenantId, @PathVariable("id") UUID id) {
		return service.get(CurrentAccess.get(), id);
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	@RequireTenantPermission(Permission.STUDENT_CREATE)
	public StudentResponse create(@PathVariable("tenantId") UUID tenantId, @Valid @RequestBody CreateStudentRequest request) {
		return service.create(CurrentAccess.get(), request);
	}

	@PatchMapping("/{id}")
	@RequireTenantPermission(Permission.STUDENT_UPDATE)
	public StudentResponse update(@PathVariable("tenantId") UUID tenantId, @PathVariable("id") UUID id,
			@Valid @RequestBody UpdateStudentRequest request) {
		return service.update(CurrentAccess.get(), id, request);
	}

	@PostMapping("/{id}/archive")
	@RequireTenantPermission(Permission.STUDENT_UPDATE)
	public StudentResponse archive(@PathVariable("tenantId") UUID tenantId, @PathVariable("id") UUID id,
			@RequestBody(required = false) ArchiveStudentRequest request) {
		return service.archive(CurrentAccess.get(), id, request == null ? null : request.effectiveTo());
	}

	@PostMapping("/{id}/restore")
	@RequireTenantPermission(Permission.STUDENT_UPDATE)
	public StudentResponse restore(@PathVariable("tenantId") UUID tenantId, @PathVariable("id") UUID id) {
		return service.restore(CurrentAccess.get(), id);
	}


	/** Mã điểm danh QR của học viên (để in thẻ). Chỉ người có quyền sửa hồ sơ xem được. */
	@GetMapping("/{id}/check-in-code")
	@RequireTenantPermission(Permission.STUDENT_UPDATE)
	public CheckInCodeResponse checkInCode(@PathVariable("tenantId") UUID tenantId, @PathVariable("id") UUID id) {
		return service.checkInCode(CurrentAccess.get(), id);
	}

	@PostMapping("/{id}/check-in-code/rotate")
	@RequireTenantPermission(Permission.STUDENT_UPDATE)
	public CheckInCodeResponse rotateCheckInCode(@PathVariable("tenantId") UUID tenantId, @PathVariable("id") UUID id) {
		return service.rotateCheckInCode(CurrentAccess.get(), id);
	}

	/** Ảnh QR (SVG) của thẻ học viên: nhúng thẳng bằng thẻ img cùng origin. */
	@GetMapping(value = "/{id}/check-in-qr.svg", produces = "image/svg+xml")
	@RequireTenantPermission(Permission.STUDENT_UPDATE)
	public ResponseEntity<byte[]> checkInQr(@PathVariable("tenantId") UUID tenantId, @PathVariable("id") UUID id) {
		return ResponseEntity.ok().contentType(MediaType.parseMediaType("image/svg+xml")).header(HttpHeaders.CACHE_CONTROL, "no-store")
				.body(QrSvg.render(service.checkInCode(CurrentAccess.get(), id).payload()));
	}

}
