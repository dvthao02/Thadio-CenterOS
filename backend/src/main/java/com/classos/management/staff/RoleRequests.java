package com.classos.management.staff;

import java.util.Set;

import com.classos.identity.access.DataScope;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

final class RoleRequests {

	private RoleRequests() {
	}

	record SystemRole(@NotNull @Size(max = 100) Set<String> permissions, @NotNull Long version) {
	}

	record Create(@NotBlank @Size(max = 60) String name, @NotNull DataScope dataScope) {
	}

	record Update(@NotBlank @Size(max = 60) String name, @NotNull @Size(max = 100) Set<String> permissions, @NotNull Long version) {
	}

}
