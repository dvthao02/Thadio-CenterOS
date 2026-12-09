package com.classos.platform.tenant;

import java.time.OffsetDateTime;
import java.util.UUID;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Dữ liệu vào, ra của đăng ký chờ duyệt. */
public final class RegistrationPayloads {

	private RegistrationPayloads() {
	}

	public record Submit(@NotBlank @Size(max = 100) String centerName, @NotBlank @Size(max = 100) String contactName,
			@NotBlank @Size(max = 30) String phone, @Size(max = 254) String email, @Size(max = 500) String note) {

		/** Không để thông tin liên hệ lọt vào log. */
		@Override
		public String toString() {
			return "Submit[***]";
		}

	}

	public enum RejectReason {
		DUPLICATE,
		UNREACHABLE,
		SPAM,
		NOT_SUITABLE,
		OTHER
	}

	public record Reject(@NotNull RejectReason reason) {
	}

	public record Item(UUID id, String centerName, String contactName, String phone, String email, String note, String status, String reason,
			UUID tenantId, OffsetDateTime createdAt, OffsetDateTime decidedAt, String decidedByName, String existingAccountName) {
	}

}
