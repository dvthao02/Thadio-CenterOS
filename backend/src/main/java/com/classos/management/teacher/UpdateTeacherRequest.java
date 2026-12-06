package com.classos.management.teacher;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/** Cập nhật toàn bộ hồ sơ (PUT-như-PATCH): trường vắng/null ở {@code phone}, {@code email} nghĩa là xóa giá trị. {@code version} là khóa lạc quan. */
public record UpdateTeacherRequest(
		@NotBlank @Size(max = 150) String fullName,
		@Pattern(regexp = "^$|.{8,20}") String phone,
		@Email @Size(max = 254) String email,
		@PositiveOrZero long version) {
}
