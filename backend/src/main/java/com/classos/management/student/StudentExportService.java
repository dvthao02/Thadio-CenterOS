package com.classos.management.student;

import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.classos.common.error.ApiException;
import com.classos.common.error.ErrorCode;
import com.classos.identity.access.AccessContext;
import com.classos.management.shared.OrganizationScope;
import com.classos.management.shared.TenantAuditService;

/**
 * Xuất toàn bộ dữ liệu của một học viên (hồ sơ, người giám hộ, ghi danh, điểm danh, hóa đơn kèm dòng, phiếu thu kèm phân bổ) thành một cấu trúc JSON
 * để đáp ứng yêu cầu truy cập/di chuyển dữ liệu cá nhân (docs/PRIVACY.md §3). Chỉ đọc, trong MỘT transaction để các phần nhất quán với nhau.
 * Mỗi lần xuất ghi audit (người thực hiện, học viên) vì đây là thao tác gom dữ liệu cá nhân hàng loạt.
 */
@Service
@Profile("!migrate-platform")
@ConditionalOnProperty(prefix = "classos.tenancy", name = "enabled", havingValue = "true", matchIfMissing = true)
public class StudentExportService {

	private final StudentExportMapper mapper;
	private final TenantAuditService audit;
	private final Clock clock;

	StudentExportService(StudentExportMapper mapper, TenantAuditService audit, Clock clock) {
		this.mapper = mapper;
		this.audit = audit;
		this.clock = clock;
	}

	@Transactional(transactionManager = "tenantTransactionManager")
	public Map<String, Object> export(AccessContext access, UUID studentId) {
		if (!OrganizationScope.covers(access)) {
			throw notFound();
		}
		Map<String, Object> student = mapper.student(studentId).orElseThrow(StudentExportService::notFound);

		Map<Object, List<Map<String, Object>>> itemsByInvoice = group(mapper.invoiceItems(studentId), "invoiceId");
		List<Map<String, Object>> invoices = new ArrayList<>();
		for (Map<String, Object> invoice : mapper.invoices(studentId)) {
			Map<String, Object> copy = new LinkedHashMap<>(invoice);
			copy.put("items", itemsByInvoice.getOrDefault(invoice.get("id"), List.of()));
			invoices.add(copy);
		}
		Map<Object, List<Map<String, Object>>> allocationsByPayment = group(mapper.allocations(studentId), "paymentId");
		List<Map<String, Object>> payments = new ArrayList<>();
		for (Map<String, Object> payment : mapper.payments(studentId)) {
			Map<String, Object> copy = new LinkedHashMap<>(payment);
			copy.put("allocations", allocationsByPayment.getOrDefault(payment.get("id"), List.of()));
			payments.add(copy);
		}

		Map<String, Object> result = new LinkedHashMap<>();
		result.put("exportedAt", OffsetDateTime.now(clock));
		result.put("student", student);
		result.put("guardians", mapper.guardians(studentId));
		result.put("enrollments", mapper.enrollments(studentId));
		result.put("attendance", mapper.attendance(studentId));
		result.put("invoices", invoices);
		result.put("payments", payments);
		audit.record(access.userId(), "student.data_exported", "student", studentId, null, null, null);
		return result;
	}

	private static Map<Object, List<Map<String, Object>>> group(List<Map<String, Object>> rows, String key) {
		return rows.stream().collect(Collectors.groupingBy(row -> row.get(key), LinkedHashMap::new, Collectors.toList()));
	}

	private static ApiException notFound() {
		return new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy học viên.");
	}

}
