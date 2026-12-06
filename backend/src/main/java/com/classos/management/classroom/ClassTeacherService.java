package com.classos.management.classroom;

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

/** Phân công giáo viên cho lớp: gỡ phân công giữ lịch sử, phân công lại khôi phục. */
@Service
@Profile("!migrate-platform")
@ConditionalOnProperty(prefix = "classos.tenancy", name = "enabled", havingValue = "true", matchIfMissing = true)
public class ClassTeacherService {

	private final ClassTeacherMapper mapper;
	private final ClassTeacherConverter converter;

	ClassTeacherService(ClassTeacherMapper mapper, ClassTeacherConverter converter) {
		this.mapper = mapper;
		this.converter = converter;
	}

	@Transactional(transactionManager = "tenantTransactionManager", readOnly = true)
	public List<ClassTeacherResponse> list(AccessContext access, UUID classId) {
		requireClass(access, classId);
		return mapper.listByClass(classId).stream().map(converter::toResponse).toList();
	}

	@Transactional(transactionManager = "tenantTransactionManager")
	public List<ClassTeacherResponse> assign(AccessContext access, UUID classId, UUID teacherId) {
		String classStatus = requireClass(access, classId);
		String teacherStatus = mapper.findTeacherStatus(teacherId)
				.orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy giáo viên."));
		if ("ARCHIVED".equals(classStatus) || !"ACTIVE".equals(teacherStatus)) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Chỉ phân công được giáo viên đang hoạt động cho lớp chưa lưu trữ.");
		}
		mapper.upsert(classId, teacherId);
		return mapper.listByClass(classId).stream().map(converter::toResponse).toList();
	}

	@Transactional(transactionManager = "tenantTransactionManager")
	public List<ClassTeacherResponse> remove(AccessContext access, UUID classId, UUID teacherId) {
		requireClass(access, classId);
		if (mapper.remove(classId, teacherId) == 0) {
			throw new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "Giáo viên này hiện không được phân công cho lớp.");
		}
		return mapper.listByClass(classId).stream().map(converter::toResponse).toList();
	}

	private String requireClass(AccessContext access, UUID classId) {
		OrganizationScope.Visibility visibility = OrganizationScope.visibility(access);
		if (visibility.none()) {
			throw classNotFound();
		}
		return mapper.findClassStatus(classId, visibility.assignedUserId()).orElseThrow(ClassTeacherService::classNotFound);
	}

	private static ApiException classNotFound() {
		return new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy lớp.");
	}

}
