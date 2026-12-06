package com.classos.management.probe;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Service tenant CHỈ có trong test, viết đúng kiểu service nghiệp vụ sau này: {@code @Transactional(tenantTransactionManager)}. */
@Service
@Profile("!migrate-platform")
@ConditionalOnProperty(prefix = "classos.tenancy", name = "enabled", havingValue = "true", matchIfMissing = true)
public class TenantProbeService {

	public record Snapshot(String searchPath, String currentUser, int backendPid) {
	}

	private final TenantProbeMapper mapper;

	TenantProbeService(TenantProbeMapper mapper) {
		this.mapper = mapper;
	}

	@Transactional(transactionManager = "tenantTransactionManager", readOnly = true)
	public List<String> branchNames() {
		return mapper.branchNames();
	}

	@Transactional(transactionManager = "tenantTransactionManager", readOnly = true)
	public Optional<String> branchName(UUID id) {
		return mapper.branchName(id);
	}

	@Transactional(transactionManager = "tenantTransactionManager")
	public Snapshot snapshot() {
		return new Snapshot(mapper.searchPath(), mapper.currentUser(), mapper.backendPid());
	}

	@Transactional(transactionManager = "tenantTransactionManager")
	public void insertBranch(UUID id, String name) {
		mapper.insertBranch(id, name);
	}

	/** Ghi rồi ném lỗi: transaction phải rollback, dòng vừa ghi không được còn. */
	@Transactional(transactionManager = "tenantTransactionManager")
	public void insertThenFail(UUID id, String name) {
		mapper.insertBranch(id, name);
		throw new IllegalStateException("lỗi cố ý để thử rollback");
	}

	/** Giao dịch độc lập lồng trong giao dịch ngoài (REQUIRES_NEW): cần connection thứ hai, ghi rồi tùy chọn ném lỗi. */
	@Transactional(transactionManager = "tenantTransactionManager", propagation = org.springframework.transaction.annotation.Propagation.REQUIRES_NEW)
	public Snapshot snapshotInNewTransaction() {
		return new Snapshot(mapper.searchPath(), mapper.currentUser(), mapper.backendPid());
	}

	@Transactional(transactionManager = "tenantTransactionManager", propagation = org.springframework.transaction.annotation.Propagation.REQUIRES_NEW)
	public void insertInNewTransactionThenFail(UUID id, String name) {
		mapper.insertBranch(id, name);
		throw new IllegalStateException("lỗi cố ý ở giao dịch trong");
	}

	// ---- Cố ý KHÔNG có transaction: dùng để chứng minh truy vấn ngoài transaction tenant bị từ chối (đóng cửa). ----

	public List<String> branchNamesOutsideTransaction() {
		return mapper.branchNames();
	}

	public Snapshot snapshotOutsideTransaction() {
		return new Snapshot(mapper.searchPath(), mapper.currentUser(), mapper.backendPid());
	}

}
