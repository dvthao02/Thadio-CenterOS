package com.classos.platform.backup;

import java.time.OffsetDateTime;
import java.util.UUID;

/** Dòng `platform.backup_runs` kèm tên người yêu cầu; MyBatis điền thẳng vào các trường. */
public class BackupRun {

	public UUID id;
	public String source;
	public String status;
	public String requestedByName;
	public OffsetDateTime requestedAt;
	public OffsetDateTime startedAt;
	public OffsetDateTime finishedAt;
	public String fileName;
	public Long sizeBytes;
	public String errorCode;
	public OffsetDateTime restoreCheckedAt;

}
