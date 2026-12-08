package com.classos.platform.care;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

/** Một dòng đọc từ database; trường công khai do MyBatis gán. */
public class CareNote {

	public UUID id;
	public UUID tenantId;
	public String tenantName;
	public String contactName;
	public String contactPhone;
	public String body;
	public LocalDate followUpOn;
	public OffsetDateTime doneAt;
	public String createdByName;
	public OffsetDateTime createdAt;

}
