package com.classos.management.classroom;

import java.time.LocalDate;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/** Cập nhật toàn bộ thông tin lớp (không đổi trạng thái hay chi nhánh): trường tùy chọn vắng nghĩa là xóa giá trị. */
public record UpdateClassroomRequest(
		@NotBlank @Size(max = 150) String name,
		@Size(max = 100) String subject,
		LocalDate startsOn,
		LocalDate endsOn,
		@PositiveOrZero long version) {
}
