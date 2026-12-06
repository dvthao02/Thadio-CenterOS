package com.classos.management.guardian;

import java.util.UUID;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.classos.common.error.ApiException;
import com.classos.common.error.ErrorCode;
import com.classos.management.shared.RecordStatus;

/** Phần của tài khoản người giám hộ nằm trong schema tenant (cột {@code guardians.user_id}). Mỗi phương thức là một transaction tenant. */
@Service
@Profile("!migrate-platform")
@ConditionalOnProperty(prefix = "classos.tenancy", name = "enabled", havingValue = "true", matchIfMissing = true)
class GuardianAccountLinkService {

	private final GuardianMapper mapper;

	GuardianAccountLinkService(GuardianMapper mapper) {
		this.mapper = mapper;
	}

	@Transactional(transactionManager = "tenantTransactionManager", readOnly = true)
	Guardian get(UUID guardianId) {
		return mapper.findById(guardianId).orElseThrow(GuardianAccountLinkService::notFound);
	}

	/** Điều kiện trước khi cấp quyền: người giám hộ tồn tại, ACTIVE, chưa có tài khoản; tài khoản chưa gắn người giám hộ khác (userId null khi chưa biết). */
	@Transactional(transactionManager = "tenantTransactionManager", readOnly = true)
	Guardian requireLinkable(UUID guardianId, UUID userId) {
		Guardian guardian = get(guardianId);
		if (guardian.getStatus() != RecordStatus.ACTIVE) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Người giám hộ đã lưu trữ, không cấp tài khoản được.");
		}
		if (guardian.getUserId() != null) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Người giám hộ đã có tài khoản. Hãy thu hồi trước nếu muốn đổi tài khoản.");
		}
		if (userId != null) {
			mapper.findIdByUser(userId).ifPresent(other -> {
				throw new ApiException(ErrorCode.RESOURCE_CONFLICT, "Tài khoản này đã gắn với một người giám hộ khác trong tổ chức.");
			});
		}
		return guardian;
	}

	/** Trả false nếu người giám hộ vừa bị gắn/lưu trữ bởi yêu cầu khác (race). Tài khoản đã gắn người khác ném DuplicateKeyException. */
	@Transactional(transactionManager = "tenantTransactionManager")
	boolean link(UUID guardianId, UUID userId) {
		return mapper.linkUser(guardianId, userId) > 0;
	}

	@Transactional(transactionManager = "tenantTransactionManager")
	void unlink(UUID guardianId) {
		mapper.unlinkUser(guardianId);
	}

	private static ApiException notFound() {
		return new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy người giám hộ.");
	}

}
