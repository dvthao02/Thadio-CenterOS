package com.classos.management.guardian;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/** Cập nhật toàn bộ hồ sơ: trường tùy chọn vắng hoặc rỗng nghĩa là xóa giá trị. {@code version} là khóa lạc quan. */
public record UpdateGuardianRequest(
		@NotBlank @Size(max = 150) String fullName,
		@Pattern(regexp = "^$|.{8,20}") String phone,
		@Email @Size(max = 254) String email,
		@PositiveOrZero long version) {
}
