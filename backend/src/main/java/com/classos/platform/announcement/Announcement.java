package com.classos.platform.announcement;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.UUID;

/** Dòng `platform.announcements` kèm tên trung tâm và người đăng; MyBatis điền thẳng vào các trường. */
public class Announcement {

	public UUID id;
	public UUID tenantId;
	public String tenantName;
	public String audience;
	public String level;
	public String title;
	public String body;
	public LocalDate startsOn;
	public LocalDate endsOn;
	public String createdByName;
	public OffsetDateTime createdAt;
	public OffsetDateTime stoppedAt;

}
