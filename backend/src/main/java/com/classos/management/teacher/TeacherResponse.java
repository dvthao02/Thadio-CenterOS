package com.classos.management.teacher;

import java.time.OffsetDateTime;
import java.util.UUID;

/** Không có {@code userId}: liên kết tài khoản là chi tiết nội bộ, chưa lộ ra API. */
public record TeacherResponse(UUID id, String fullName, String phone, String email, TeacherStatus status,
		OffsetDateTime createdAt, OffsetDateTime updatedAt, long version) {
}
