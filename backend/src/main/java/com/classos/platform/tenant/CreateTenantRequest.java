package com.classos.platform.tenant;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * {@code ownerIdentifier} là email hoặc số điện thoại của chủ. Chưa có tài khoản thì phải gửi {@code ownerDisplayName}
 * để tạo mới. Đã có tài khoản thì chỉ gắn vào (và bỏ qua tên) khi {@code useExistingAccount} là true, nếu không trả {@code ACCOUNT_EXISTS}.
 */
public record CreateTenantRequest(
		@NotBlank @Size(max = SlugPolicy.MAX_LENGTH) String slug,
		@NotBlank @Size(max = 100) String name,
		@NotBlank @Size(max = 254) String ownerIdentifier,
		@Size(max = 100) String ownerDisplayName,
		Boolean useExistingAccount) {

	/** Chủ đã có tài khoản. */
	public CreateTenantRequest(String slug, String name, String ownerIdentifier) {
		this(slug, name, ownerIdentifier, null, true);
	}

	/** Không để email/số điện thoại của chủ lọt vào log khi ai đó in đối tượng này. */
	@Override
	public String toString() {
		return "CreateTenantRequest[slug=" + slug + ", name=" + name + ", ownerIdentifier=***]";
	}

}
