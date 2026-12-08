package com.classos.platform.tenant;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import com.classos.tenancy.registry.TenantStatus;
import com.classos.tenancy.registry.Tenant;

class TenantConverterTest {

	private final TenantConverter converter = new TenantConverterImpl();

	@Test
	@DisplayName("Chuyển đúng các trường công khai từ entity sang response")
	void shouldMapPublicFieldsWhenConvertingToResponse() {
		Tenant tenant = new Tenant();
		tenant.setId(UUID.randomUUID());
		tenant.setSlug("lop-toan-co-a");
		tenant.setName("Lớp Toán cô A");
		tenant.setSchemaName("tnaaa111");
		tenant.setStatus(TenantStatus.ACTIVE);
		tenant.setCreatedAt(OffsetDateTime.parse("2026-12-03T10:00:00+07:00"));
		tenant.setUpdatedAt(OffsetDateTime.parse("2026-12-03T11:00:00+07:00"));
		tenant.setVersion(5);

		TenantResponse response = converter.toResponse(tenant);

		assertThat(response.id()).isEqualTo(tenant.getId());
		assertThat(response.slug()).isEqualTo("lop-toan-co-a");
		assertThat(response.name()).isEqualTo("Lớp Toán cô A");
		assertThat(response.status()).isEqualTo(TenantStatus.ACTIVE);
		assertThat(response.createdAt()).isEqualTo(tenant.getCreatedAt());
		assertThat(response.updatedAt()).isEqualTo(tenant.getUpdatedAt());
	}

	@Test
	@DisplayName("Chuyển chủ tổ chức chỉ gồm id, tên hiển thị và đã từng đăng nhập; không có email, số điện thoại")
	void shouldMapOwnerToResponse() {
		com.classos.identity.membership.OwnerRow row = new com.classos.identity.membership.OwnerRow();
		UUID userId = UUID.randomUUID();
		row.setUserId(userId);
		row.setDisplayName("Cô Lan");

		TenantDetailResponse.OwnerResponse owner = converter.toOwnerResponse(row);

		assertThat(owner.userId()).isEqualTo(userId);
		assertThat(owner.displayName()).isEqualTo("Cô Lan");
		assertThat(Arrays.stream(TenantDetailResponse.OwnerResponse.class.getRecordComponents()).map(c -> c.getName()))
				.containsExactly("userId", "displayName", "hasSignedIn");
	}

	@Test
	@DisplayName("Chi tiết tổ chức không lộ schemaName (có version để sửa an toàn)")
	void shouldNotExposeInternalFieldsInDetail() {
		assertThat(Arrays.stream(TenantDetailResponse.class.getRecordComponents()).map(c -> c.getName()))
				.doesNotContain("schemaName").contains("version");
	}

	@Test
	@DisplayName("Response không có trường nội bộ schemaName và version")
	void shouldNotExposeInternalFieldsInResponse() {
		assertThat(Arrays.stream(TenantResponse.class.getRecordComponents()).map(component -> component.getName()))
				.doesNotContain("schemaName", "version");
	}

}
