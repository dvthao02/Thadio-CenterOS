package com.classos.platform.provisioning;

/** Trạng thái job tạo schema; khớp ràng buộc {@code ck_provision_jobs_status} (V005). */
public enum ProvisionJobStatus {
	PENDING,
	RUNNING,
	SUCCEEDED,
	FAILED
}
