package com.classos.platform.tenant;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Thay toàn bộ hồ sơ: trường liên hệ vắng, null hoặc rỗng nghĩa là xóa. {@code version} là phiên bản đang xem. */
public record UpdateTenantRequest(
		@NotBlank @Size(max = 100) String name,
		@Size(max = 100) String contactName,
		@Size(max = 30) String contactPhone,
		@Size(max = 254) String contactEmail,
		@NotNull Long version) {

	/** Không để thông tin liên hệ lọt vào log. */
	@Override
	public String toString() {
		return "UpdateTenantRequest[name=" + name + ", contact=***, version=" + version + "]";
	}

}
