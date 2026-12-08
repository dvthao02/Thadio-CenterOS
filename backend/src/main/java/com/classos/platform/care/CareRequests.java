package com.classos.platform.care;

import java.time.LocalDate;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class CareRequests {

	private CareRequests() {
	}

	/** {@code followUpOn} null = chỉ ghi chú, không hẹn. */
	public record Create(@NotBlank @Size(max = 2000) String body, LocalDate followUpOn) {
	}

}
