package com.classos.platform.tenant;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** {@code ownerIdentifier} là email hoặc số điện thoại của một tài khoản đã tồn tại. */
public record CreateTenantRequest(
		@NotBlank @Size(max = SlugPolicy.MAX_LENGTH) String slug,
		@NotBlank @Size(max = 100) String name,
		@NotBlank @Size(max = 254) String ownerIdentifier) {

	/** Không để email/số điện thoại của chủ lọt vào log khi ai đó in đối tượng này. */
	@Override
	public String toString() {
		return "CreateTenantRequest[slug=" + slug + ", name=" + name + ", ownerIdentifier=***]";
	}

}
