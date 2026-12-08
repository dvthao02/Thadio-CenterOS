package com.classos.platform.announcement;

import java.time.LocalDate;
import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class AnnouncementRequests {

	private AnnouncementRequests() {
	}

	/** {@code tenantId} null = mọi trung tâm. {@code startsOn} trống = hôm nay. */
	public record Publish(UUID tenantId, @NotNull @Pattern(regexp = "STAFF|MANAGERS") String audience, @NotNull @Pattern(regexp = "INFO|WARNING") String level,
			@NotBlank @Size(max = 150) String title, @NotBlank @Size(max = 1000) String body, LocalDate startsOn, @NotNull LocalDate endsOn) {
	}

}
