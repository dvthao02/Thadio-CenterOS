package com.classos.tenancy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class TenantSearchPathTest {

	@Test
	@DisplayName("search_path của tenant: pg_catalog đứng trước rồi đến đúng một schema tenant; không có public, không có tenant khác")
	void shouldBuildSearchPathWithCatalogFirst() {
		assertThat(TenantSearchPath.valueFor("tnk7m2qx")).isEqualTo("pg_catalog, tnk7m2qx");
		assertThat(TenantSearchPath.valueFor("tnk7m2qx")).doesNotContain("public").doesNotContain("$user");
		assertThat(TenantSearchPath.DEFAULT).isEqualTo("pg_catalog");
	}

	@ParameterizedTest
	@NullSource
	@ValueSource(strings = { "", "public", "platform", "tnabc", "TNABCDEF", "tnabcde\"; DROP SCHEMA platform; --", "tnabc,def", "tn abcd1", "tnabcdef, public" })
	@DisplayName("Tên không đúng định dạng không bao giờ vào được search_path")
	void shouldRejectInvalidSchemaNames(String schema) {
		assertThatThrownBy(() -> TenantSearchPath.valueFor(schema)).isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> new TenantContext(UUID.randomUUID(), schema)).isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	@DisplayName("TenantContext cần tenantId")
	void shouldRequireTenantId() {
		assertThatThrownBy(() -> new TenantContext(null, "tnabc123")).isInstanceOf(IllegalArgumentException.class);
	}

}
