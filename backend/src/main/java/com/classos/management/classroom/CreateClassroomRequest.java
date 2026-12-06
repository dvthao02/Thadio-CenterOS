package com.classos.management.classroom;

import java.time.LocalDate;
import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Lớp mới luôn ở DRAFT. {@code branchId} vắng thì dùng chi nhánh mặc định. */
public record CreateClassroomRequest(
		@NotBlank @Size(max = 150) String name,
		@Size(max = 100) String subject,
		UUID branchId,
		LocalDate startsOn,
		LocalDate endsOn) {
}
