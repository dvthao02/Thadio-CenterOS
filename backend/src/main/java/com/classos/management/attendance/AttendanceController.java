package com.classos.management.attendance;

import java.util.UUID;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.classos.identity.access.Permission;
import com.classos.management.shared.CurrentAccess;
import com.classos.security.RequireTenantPermission;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/v1/tenants/{tenantId}/classes/{classId}/sessions/{sessionId}")
@Profile("!migrate-platform")
@ConditionalOnProperty(prefix = "classos.tenancy", name = "enabled", havingValue = "true", matchIfMissing = true)
public class AttendanceController {

	private final AttendanceService service;

	AttendanceController(AttendanceService service) {
		this.service = service;
	}

	@GetMapping("/attendance")
	@RequireTenantPermission(Permission.ATTENDANCE_READ)
	public AttendanceSheetResponse sheet(@PathVariable("tenantId") UUID tenantId, @PathVariable("classId") UUID classId,
			@PathVariable("sessionId") UUID sessionId) {
		return service.sheet(CurrentAccess.get(), classId, sessionId);
	}

	@PutMapping("/attendance")
	@RequireTenantPermission(Permission.ATTENDANCE_WRITE)
	public AttendanceSheetResponse mark(@PathVariable("tenantId") UUID tenantId, @PathVariable("classId") UUID classId,
			@PathVariable("sessionId") UUID sessionId, @Valid @RequestBody MarkAttendanceRequest request) {
		return service.mark(CurrentAccess.get(), classId, sessionId, request);
	}

	/** Điểm danh một học viên bằng mã quét từ thẻ QR (xem {@code POST /students/{id}/check-in-code}). */
	@PostMapping("/check-in")
	@RequireTenantPermission(Permission.ATTENDANCE_WRITE)
	public CheckInResponse checkIn(@PathVariable("tenantId") UUID tenantId, @PathVariable("classId") UUID classId,
			@PathVariable("sessionId") UUID sessionId, @Valid @RequestBody CheckInRequest request) {
		return service.checkIn(CurrentAccess.get(), classId, sessionId, request);
	}

	@PostMapping("/complete")
	@RequireTenantPermission(Permission.ATTENDANCE_WRITE)
	public AttendanceSheetResponse complete(@PathVariable("tenantId") UUID tenantId, @PathVariable("classId") UUID classId,
			@PathVariable("sessionId") UUID sessionId) {
		return service.complete(CurrentAccess.get(), classId, sessionId);
	}

	@PostMapping("/attendance/adjust")
	@RequireTenantPermission(Permission.ATTENDANCE_ADJUST)
	public AttendanceSheetResponse adjust(@PathVariable("tenantId") UUID tenantId, @PathVariable("classId") UUID classId,
			@PathVariable("sessionId") UUID sessionId, @Valid @RequestBody AdjustAttendanceRequest request) {
		return service.adjust(CurrentAccess.get(), classId, sessionId, request);
	}

}
