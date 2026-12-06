package com.classos.management.guardian;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateGuardianRequest(
		@NotBlank @Size(max = 150) String fullName,
		@Pattern(regexp = "^$|.{8,20}") String phone,
		@Email @Size(max = 254) String email) {
}
