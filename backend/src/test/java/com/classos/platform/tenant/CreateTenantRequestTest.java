package com.classos.platform.tenant;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class CreateTenantRequestTest {

	@Test
	@DisplayName("toString không để lộ email/số điện thoại của chủ tổ chức")
	void shouldNotLeakOwnerIdentifierInToString() {
		CreateTenantRequest request = new CreateTenantRequest("lop-a", "Lớp A", "chu.that@example.com");

		assertThat(request.toString()).doesNotContain("chu.that@example.com").contains("lop-a");
	}

}
