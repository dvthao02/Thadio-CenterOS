package com.classos.platform.tenant;

import com.classos.identity.account.IdentityConfirmation;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

final class TenantOwnerRequests {

	private TenantOwnerRequests() {
	}

	/** {@code displayName} chỉ cần khi chủ chưa có tài khoản; đã có thì cần {@code useExistingAccount}. */
	record Add(@NotBlank @Size(max = 254) String identifier, @Size(max = 200) String displayName, Boolean useExistingAccount,
			@NotNull @Valid IdentityConfirmation confirmation) {
	}

	record Remove(@NotNull @Valid IdentityConfirmation confirmation) {
	}

}
