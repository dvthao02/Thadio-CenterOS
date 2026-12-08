package com.classos.platform.account;

import com.classos.identity.account.IdentityConfirmation;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

final class AccountRequests {

	private AccountRequests() {
	}

	/** {@code identifier} là email hoặc số điện thoại. */
	record Create(@NotBlank @Size(max = 254) String identifier, @NotBlank @Size(max = 200) String displayName) {
	}

	/** {@code displayName} chỉ cần khi chưa có tài khoản. */
	record AddAdmin(@NotBlank @Size(max = 254) String identifier, @Size(max = 200) String displayName,
			@NotNull @Valid IdentityConfirmation confirmation) {
	}

	record Confirm(@NotNull @Valid IdentityConfirmation confirmation) {
	}

}
