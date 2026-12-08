package com.classos.identity.account;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RedeemPasswordLinkRequest(@NotBlank @Size(max = 100) String token, @NotBlank String newPassword) {

	/** Token và mật khẩu không được lọt vào log khi ai đó in đối tượng này. */
	@Override
	public String toString() {
		return "RedeemPasswordLinkRequest[token=***, newPassword=***]";
	}

}
