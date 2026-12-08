package com.classos.platform.support;

import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class SupportRequests {

	private SupportRequests() {
	}

	public record Create(@NotNull UUID tenantId, @NotBlank @Size(max = 200) String title, @Size(max = 2000) String note) {
	}

	public record AddNote(@NotBlank @Size(max = 2000) String body) {
	}

	public record ChangeStatus(@NotNull SupportStatus status, @NotNull Integer version) {
	}

}
