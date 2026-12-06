package com.classos.management.fee;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.classos.common.error.ApiException;
import com.classos.common.error.ErrorCode;
import com.classos.identity.access.AccessContext;
import com.classos.management.shared.BusinessCalendar;
import com.classos.management.shared.OrganizationScope;
import com.classos.management.shared.TenantAuditService;

/**
 * Gán chính sách học phí cho ghi danh theo hiệu lực (AGENTS.md §5.4 bước 1). Mỗi lần gán đóng dòng đang mở ở ngày liền trước và mở dòng mới,
 * nên lịch sử không bị ghi đè; ngày bắt đầu mới phải sau ngày bắt đầu của dòng đang mở và không trước ngày ghi danh bắt đầu. Khóa dòng ghi danh
 * để hai lần gán đồng thời xếp hàng; mỗi lần gán ghi audit vì ảnh hưởng tới học phí.
 */
@Service
@Profile("!migrate-platform")
@ConditionalOnProperty(prefix = "classos.tenancy", name = "enabled", havingValue = "true", matchIfMissing = true)
public class FeeAssignmentService {

	private final FeeAssignmentMapper mapper;
	private final FeeAssignmentConverter converter;
	private final BusinessCalendar calendar;
	private final TenantAuditService audit;

	FeeAssignmentService(FeeAssignmentMapper mapper, FeeAssignmentConverter converter, BusinessCalendar calendar, TenantAuditService audit) {
		this.mapper = mapper;
		this.converter = converter;
		this.calendar = calendar;
		this.audit = audit;
	}

	@Transactional(transactionManager = "tenantTransactionManager", readOnly = true)
	public List<FeeAssignmentResponse> list(AccessContext access, UUID classId, UUID enrollmentId) {
		requireScope(access);
		mapper.findEnrollment(classId, enrollmentId).orElseThrow(FeeAssignmentService::notFound);
		return mapper.listByEnrollment(enrollmentId).stream().map(converter::toResponse).toList();
	}

	@Transactional(transactionManager = "tenantTransactionManager")
	public FeeAssignmentResponse assign(AccessContext access, UUID classId, UUID enrollmentId, AssignFeePolicyRequest request) {
		requireScope(access);
		EnrollmentRef enrollment = mapper.lockEnrollment(classId, enrollmentId).orElseThrow(FeeAssignmentService::notFound);
		if (!"ACTIVE".equals(enrollment.getStatus())) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Ghi danh đã kết thúc, không gán chính sách học phí mới được.");
		}
		String policyStatus = mapper.findPolicyStatus(request.feePolicyId())
				.orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy chính sách học phí."));
		if (!"ACTIVE".equals(policyStatus)) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Chính sách học phí đã lưu trữ, không gán mới được.");
		}
		LocalDate from = request.effectiveFrom() != null ? request.effectiveFrom() : calendar.today();
		if (from.isBefore(enrollment.getEffectiveFrom())) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "Chính sách không được có hiệu lực trước ngày ghi danh bắt đầu (" + enrollment.getEffectiveFrom() + ").");
		}
		FeeAssignment latest = mapper.findLatest(enrollmentId).orElse(null);
		if (latest != null && !from.isAfter(latest.getEffectiveFrom())) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT,
					"Chính sách hiện tại bắt đầu từ " + latest.getEffectiveFrom() + "; ngày hiệu lực mới phải sau ngày đó.");
		}
		mapper.closeOpen(enrollmentId, from.minusDays(1));
		UUID id = mapper.insert(enrollmentId, request.feePolicyId(), from, access.userId());
		audit.record(access.userId(), "fee.policy_assigned", "enrollment", enrollmentId, latest == null ? null : latest.getFeePolicyId().toString(),
				request.feePolicyId() + "@" + from, null);
		return mapper.listByEnrollment(enrollmentId).stream().filter(item -> item.getId().equals(id)).findFirst().map(converter::toResponse).orElseThrow();
	}

	private static void requireScope(AccessContext access) {
		if (!OrganizationScope.covers(access)) {
			throw notFound();
		}
	}

	private static ApiException notFound() {
		return new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy ghi danh.");
	}

}
