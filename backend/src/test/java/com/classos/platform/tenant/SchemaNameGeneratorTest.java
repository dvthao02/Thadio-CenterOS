package com.classos.platform.tenant;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashSet;
import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class SchemaNameGeneratorTest {

	@Test
	@DisplayName("Tên schema luôn là tn + 6 ký tự [a-z0-9]")
	void shouldAlwaysMatchSchemaNameFormat() {
		for (int i = 0; i < 2000; i++) {
			assertThat(SchemaNameGenerator.next()).matches("^tn[a-z0-9]{6}$");
		}
	}

	@Test
	@DisplayName("Các lần sinh khác nhau (không cố định, không suy ra từ đầu vào nào)")
	void shouldProduceVariedNames() {
		Set<String> names = new HashSet<>();
		for (int i = 0; i < 500; i++) {
			names.add(SchemaNameGenerator.next());
		}
		assertThat(names.size()).isGreaterThan(490);
	}

}
