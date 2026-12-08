package com.classos.platform.provisioning;

import java.time.OffsetDateTime;

/** Một dòng {@code platform.worker_heartbeats}; MyBatis điền thẳng vào các trường. */
public class WorkerHeartbeat {

	public OffsetDateTime startedAt;
	public OffsetDateTime lastSeenAt;

}
