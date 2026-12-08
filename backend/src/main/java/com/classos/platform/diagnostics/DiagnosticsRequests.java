package com.classos.platform.diagnostics;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

final class DiagnosticsRequests {

	private DiagnosticsRequests() {
	}

	record ChangeStatus(@NotNull ErrorStatus status) {
	}

	record BrowserError(@Size(max = 200) String type, @NotBlank @Size(max = 2000) String message, @Size(max = 12000) String stack,
			@Size(max = 300) String path, @Pattern(regexp = "[0-9a-f]{32}") String traceId) {
	}

}
