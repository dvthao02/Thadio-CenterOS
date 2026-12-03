package com.classos.platform.provisioning;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class TenantSchemaNameTest {

	@Test
	@DisplayName("Tên đúng định dạng được chấp nhận và đặt trong dấu nháy kép")
	void shouldAcceptValidNameAndQuoteIt() {
		assertThat(TenantSchemaName.requireValid("tnk7m2qx")).isEqualTo("tnk7m2qx");
		assertThat(TenantSchemaName.quoted("tn000000")).isEqualTo("\"tn000000\"");
	}

	@ParameterizedTest
	@NullSource
	@ValueSource(strings = { "", "tn", "tnabcde", "tnabcdefg", "TNabcdef", "tnABCDEF", "xxabcdef", "tn-bcdef", "tn bcdef",
			"tnabcde\"", "tnabc\"; DROP SCHEMA platform; --", "platform", "public", "tnabcdé", "tnabcdef\n" })
	@DisplayName("Mọi tên sai định dạng đều bị từ chối (chống chèn SQL vào DDL)")
	void shouldRejectInvalidNames(String name) {
		assertThatThrownBy(() -> TenantSchemaName.requireValid(name)).isInstanceOf(ProvisioningException.class);
		assertThatThrownBy(() -> TenantSchemaName.quoted(name)).isInstanceOf(ProvisioningException.class);
	}

}
