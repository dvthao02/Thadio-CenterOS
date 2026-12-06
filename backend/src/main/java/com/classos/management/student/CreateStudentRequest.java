package com.classos.management.student;

import java.time.LocalDate;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record CreateStudentRequest(
		@NotBlank @Size(max = 150) String fullName,
		@Past LocalDate birthDate,
		@Pattern(regexp = "^$|.{8,20}") String phone,
		@Email @Size(max = 254) String email,
		@Size(max = 1000) String note) {
}
