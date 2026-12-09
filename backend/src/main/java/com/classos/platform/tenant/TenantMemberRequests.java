package com.classos.platform.tenant;

import java.util.Set;

import com.classos.identity.account.IdentityConfirmation;
import com.classos.identity.membership.TenantRole;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

final class TenantMemberRequests {

	private TenantMemberRequests() {
	}

	/** {@code displayName} chỉ cần khi người này chưa có tài khoản; đã có thì cần {@code useExistingAccount}. */
	record Add(@NotBlank @Size(max = 254) String identifier, @Size(max = 200) String displayName, Boolean useExistingAccount,
			@NotEmpty Set<@NotNull TenantRole> roles, @NotNull @Valid IdentityConfirmation confirmation) {
	}

	record Remove(@NotNull @Valid IdentityConfirmation confirmation) {
	}

}
