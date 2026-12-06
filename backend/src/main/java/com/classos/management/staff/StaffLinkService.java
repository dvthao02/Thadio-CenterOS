package com.classos.management.staff;

import java.util.List;
import java.util.UUID;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.classos.common.error.ApiException;
import com.classos.common.error.ErrorCode;

/** Phần của nhân sự nằm trong schema tenant: liên kết tài khoản (platform) với hồ sơ giáo viên. Mỗi phương thức là một transaction tenant. */
@Service
@Profile("!migrate-platform")
@ConditionalOnProperty(prefix = "classos.tenancy", name = "enabled", havingValue = "true", matchIfMissing = true)
class StaffLinkService {

	private final StaffMapper mapper;

	StaffLinkService(StaffMapper mapper) {
		this.mapper = mapper;
	}

	@Transactional(transactionManager = "tenantTransactionManager", readOnly = true)
	List<TeacherLink> findLinked() {
		return mapper.findLinked();
	}

	/** Kiểm tra trước khi cấp quyền: hồ sơ tồn tại, ACTIVE, và không gắn với tài khoản khác; tài khoản không gắn với hồ sơ khác. */
	@Transactional(transactionManager = "tenantTransactionManager", readOnly = true)
	void requireLinkable(UUID teacherId, UUID userId) {
		TeacherLink teacher = mapper.findTeacher(teacherId)
				.orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy giáo viên."));
		if (!"ACTIVE".equals(teacher.getStatus())) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Hồ sơ giáo viên đã lưu trữ, không gắn tài khoản được.");
		}
		if (teacher.getUserId() != null && !teacher.getUserId().equals(userId)) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Hồ sơ giáo viên đã gắn với một tài khoản khác.");
		}
		mapper.findTeacherIdByUser(userId).filter(other -> !other.equals(teacherId)).ifPresent(other -> {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Tài khoản đã gắn với một hồ sơ giáo viên khác.");
		});
	}

	/** Gắn tài khoản vào hồ sơ. Trả false nếu hồ sơ vừa bị người khác gắn hoặc lưu trữ (race); gắn lại đúng tài khoản đó là thành công. */
	@Transactional(transactionManager = "tenantTransactionManager")
	boolean link(UUID teacherId, UUID userId) {
		if (mapper.link(teacherId, userId) > 0) {
			return true;
		}
		return mapper.findTeacher(teacherId).map(teacher -> userId.equals(teacher.getUserId())).orElse(false);
	}

	@Transactional(transactionManager = "tenantTransactionManager")
	void unlink(UUID userId) {
		mapper.unlinkUser(userId);
	}

}
