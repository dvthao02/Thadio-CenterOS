package com.classos.platform.role;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.classos.identity.account.IdentityConfirmation;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Mọi thay đổi quyền đều phải nhập lại mật khẩu. */
final class StaffRoleRequests {

	private StaffRoleRequests() {
	}

	record Create(@NotBlank @Size(max = 60) String name, @NotNull @Valid IdentityConfirmation confirmation) {
	}

	record RoleChange(@NotNull UUID id, @NotBlank @Size(max = 60) String name, @NotNull @Size(max = 100) Set<String> permissions,
			@NotNull Long version) {
	}

	/** Lưu cả bảng một lần để chỉ phải xác nhận một lần. */
	record Save(@NotEmpty @Size(max = 20) List<@Valid RoleChange> roles, @NotNull @Valid IdentityConfirmation confirmation) {
	}

	record Confirm(@NotNull @Valid IdentityConfirmation confirmation) {
	}

	/** {@code identifier} là email hoặc số điện thoại; {@code displayName} chỉ cần khi chưa có tài khoản. */
	record AddStaff(@NotBlank @Size(max = 254) String identifier, @Size(max = 200) String displayName,
			@NotEmpty @Size(max = 20) Set<UUID> roleIds, @NotNull @Valid IdentityConfirmation confirmation) {
	}

	/** {@code roleIds} rỗng nghĩa là gỡ quyền vào Admin Portal. */
	record AssignStaff(@NotNull @Size(max = 20) Set<UUID> roleIds, @NotNull @Valid IdentityConfirmation confirmation) {
	}

}
