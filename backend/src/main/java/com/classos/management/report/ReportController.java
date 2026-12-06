package com.classos.management.report;

import java.time.LocalDate;
import java.util.UUID;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.classos.identity.access.Permission;
import com.classos.management.report.ReportResponses.AttendanceSummaryPage;
import com.classos.management.report.ReportResponses.CollectionsReport;
import com.classos.management.report.ReportResponses.ReceivablesReport;
import com.classos.management.shared.CurrentAccess;
import com.classos.security.RequireTenantPermission;

@RestController
@RequestMapping("/api/v1/tenants/{tenantId}/reports")
@Profile("!migrate-platform")
@ConditionalOnProperty(prefix = "classos.tenancy", name = "enabled", havingValue = "true", matchIfMissing = true)
public class ReportController {

	private static final MediaType CSV = MediaType.parseMediaType("text/csv;charset=UTF-8");

	private final ReportService service;

	ReportController(ReportService service) {
		this.service = service;
	}

	@GetMapping("/receivables")
	@RequireTenantPermission(Permission.REPORT_READ)
	public ReceivablesReport receivables(@PathVariable("tenantId") UUID tenantId, @RequestParam(name = "studentId", required = false) UUID studentId,
			@RequestParam(name = "periodFrom", required = false) String periodFrom, @RequestParam(name = "periodTo", required = false) String periodTo,
			@RequestParam(name = "page", defaultValue = "0") int page, @RequestParam(name = "size", defaultValue = "20") int size) {
		return service.receivables(CurrentAccess.get(), studentId, periodFrom, periodTo, page, size);
	}

	@GetMapping("/receivables.csv")
	@RequireTenantPermission(Permission.REPORT_READ)
	public ResponseEntity<byte[]> receivablesCsv(@PathVariable("tenantId") UUID tenantId, @RequestParam(name = "studentId", required = false) UUID studentId,
			@RequestParam(name = "periodFrom", required = false) String periodFrom, @RequestParam(name = "periodTo", required = false) String periodTo) {
		return csv(service.receivablesCsv(CurrentAccess.get(), studentId, periodFrom, periodTo));
	}

	@GetMapping("/collections")
	@RequireTenantPermission(Permission.REPORT_READ)
	public CollectionsReport collections(@PathVariable("tenantId") UUID tenantId,
			@RequestParam(name = "from", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
			@RequestParam(name = "to", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
		return service.collections(CurrentAccess.get(), from, to);
	}

	@GetMapping("/collections.csv")
	@RequireTenantPermission(Permission.REPORT_READ)
	public ResponseEntity<byte[]> collectionsCsv(@PathVariable("tenantId") UUID tenantId,
			@RequestParam(name = "from", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
			@RequestParam(name = "to", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
		return csv(service.collectionsCsv(CurrentAccess.get(), from, to));
	}

	@GetMapping("/attendance")
	@RequireTenantPermission(Permission.REPORT_READ)
	public AttendanceSummaryPage attendance(@PathVariable("tenantId") UUID tenantId,
			@RequestParam(name = "from", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
			@RequestParam(name = "to", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
			@RequestParam(name = "classId", required = false) UUID classId, @RequestParam(name = "studentId", required = false) UUID studentId,
			@RequestParam(name = "page", defaultValue = "0") int page, @RequestParam(name = "size", defaultValue = "20") int size) {
		return service.attendance(CurrentAccess.get(), from, to, classId, studentId, page, size);
	}

	@GetMapping("/attendance.csv")
	@RequireTenantPermission(Permission.REPORT_READ)
	public ResponseEntity<byte[]> attendanceCsv(@PathVariable("tenantId") UUID tenantId,
			@RequestParam(name = "from", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
			@RequestParam(name = "to", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
			@RequestParam(name = "classId", required = false) UUID classId, @RequestParam(name = "studentId", required = false) UUID studentId) {
		return csv(service.attendanceCsv(CurrentAccess.get(), from, to, classId, studentId));
	}

	private static ResponseEntity<byte[]> csv(ReportService.CsvFile file) {
		return ResponseEntity.ok().contentType(CSV)
				.header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(file.fileName()).build().toString())
				.header(HttpHeaders.CACHE_CONTROL, "no-store").body(file.content());
	}

}
