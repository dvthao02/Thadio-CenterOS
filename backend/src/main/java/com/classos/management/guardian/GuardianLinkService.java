package com.classos.management.guardian;

import java.util.List;
import java.util.UUID;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.classos.common.error.ApiException;
import com.classos.common.error.ErrorCode;
import com.classos.identity.access.AccessContext;
import com.classos.management.shared.OrganizationScope;

/**
 * Liên kết học viên – người giám hộ (Q11): nhiều người giám hộ cho một học viên, tối đa một người chính, thu hồi có hiệu lực ngay và
 * giữ lịch sử. Quyền truy cập của phụ huynh (TASK-024) chỉ tính từ liên kết ACTIVE.
 */
@Service
@Profile("!migrate-platform")
@ConditionalOnProperty(prefix = "classos.tenancy", name = "enabled", havingValue = "true", matchIfMissing = true)
public class GuardianLinkService {

	private final GuardianLinkMapper mapper;
	private final GuardianLinkConverter converter;

	GuardianLinkService(GuardianLinkMapper mapper, GuardianLinkConverter converter) {
		this.mapper = mapper;
		this.converter = converter;
	}

	@Transactional(transactionManager = "tenantTransactionManager", readOnly = true)
	public List<GuardianLinkResponse> list(AccessContext access, UUID studentId) {
		requireStudent(access, studentId);
		return mapper.listByStudent(studentId).stream().map(converter::toResponse).toList();
	}

	@Transactional(transactionManager = "tenantTransactionManager")
	public List<GuardianLinkResponse> link(AccessContext access, UUID studentId, UUID guardianId, LinkGuardianRequest request) {
		String studentStatus = requireStudent(access, studentId);
		String guardianStatus = mapper.findGuardianStatus(guardianId)
				.orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy người giám hộ."));
		if (!"ACTIVE".equals(studentStatus) || !"ACTIVE".equals(guardianStatus)) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Chỉ liên kết được học viên và người giám hộ đang hoạt động.");
		}
		if (request.isPrimary()) {
			mapper.demoteOtherPrimaries(studentId, guardianId);
		}
		mapper.upsert(studentId, guardianId, request.relationship(), request.isPrimary());
		return mapper.listByStudent(studentId).stream().map(converter::toResponse).toList();
	}

	@Transactional(transactionManager = "tenantTransactionManager")
	public List<GuardianLinkResponse> revoke(AccessContext access, UUID studentId, UUID guardianId) {
		requireStudent(access, studentId);
		if (mapper.revoke(studentId, guardianId) == 0) {
			throw new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "Không có liên kết đang hiệu lực giữa học viên và người giám hộ này.");
		}
		return mapper.listByStudent(studentId).stream().map(converter::toResponse).toList();
	}

	private String requireStudent(AccessContext access, UUID studentId) {
		if (!OrganizationScope.covers(access)) {
			throw studentNotFound();
		}
		return mapper.findStudentStatus(studentId).orElseThrow(GuardianLinkService::studentNotFound);
	}

	private static ApiException studentNotFound() {
		return new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy học viên.");
	}

}
