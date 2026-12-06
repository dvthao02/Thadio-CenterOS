package com.classos.management.branch;

import java.util.List;
import java.util.UUID;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.classos.common.error.ApiException;
import com.classos.common.error.ErrorCode;

@Service
@Profile("!migrate-platform")
@ConditionalOnProperty(prefix = "classos.tenancy", name = "enabled", havingValue = "true", matchIfMissing = true)
public class BranchService {

	private final BranchMapper mapper;
	private final BranchConverter converter;

	BranchService(BranchMapper mapper, BranchConverter converter) {
		this.mapper = mapper;
		this.converter = converter;
	}

	@Transactional(transactionManager = "tenantTransactionManager", readOnly = true)
	public List<BranchResponse> list() {
		return mapper.list().stream().map(converter::toResponse).toList();
	}

	@Transactional(transactionManager = "tenantTransactionManager")
	public BranchResponse rename(UUID id, UpdateBranchRequest request) {
		String name = request.name().strip();
		if (name.isEmpty()) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "Tên chi nhánh không được để trống.");
		}
		Branch current = mapper.findById(id)
				.orElseThrow(() -> new ApiException(ErrorCode.RESOURCE_NOT_FOUND, "Không tìm thấy chi nhánh."));
		if (mapper.rename(id, name, request.version()) == 0) {
			throw new ApiException(ErrorCode.RESOURCE_CONFLICT,
					"Chi nhánh đã được người khác thay đổi (phiên bản " + current.getVersion() + "). Hãy tải lại rồi thử lại.");
		}
		return converter.toResponse(mapper.findById(id).orElseThrow());
	}

}
