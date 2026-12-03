package com.classos.platform.tenant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import com.classos.common.error.ApiException;
import com.classos.common.error.ErrorCode;

class SlugPolicyTest {

	@Test
	@DisplayName("Chuẩn hóa: cắt khoảng trắng và chữ thường")
	void shouldNormalizeCaseAndWhitespace() {
		assertThat(SlugPolicy.normalizeAndValidate("  Lop-Toan-01 ")).isEqualTo("lop-toan-01");
	}

	@ParameterizedTest
	@ValueSource(strings = { "", "   ", "-abc", "abc-", "a--b", "a_b", "có-dấu", "a b", "a.b", "a/b", "../x" })
	@DisplayName("Slug sai định dạng bị từ chối VALIDATION_FAILED")
	void shouldRejectBadFormat(String raw) {
		assertThatThrownBy(() -> SlugPolicy.normalizeAndValidate(raw))
				.isInstanceOfSatisfying(ApiException.class,
						e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.VALIDATION_FAILED));
	}

	@Test
	@DisplayName("Slug null hoặc dài quá giới hạn bị từ chối")
	void shouldRejectNullAndTooLong() {
		assertThatThrownBy(() -> SlugPolicy.normalizeAndValidate(null)).isInstanceOf(ApiException.class);
		assertThat(SlugPolicy.normalizeAndValidate("a".repeat(SlugPolicy.MAX_LENGTH))).hasSize(SlugPolicy.MAX_LENGTH);
		assertThatThrownBy(() -> SlugPolicy.normalizeAndValidate("a".repeat(SlugPolicy.MAX_LENGTH + 1)))
				.isInstanceOf(ApiException.class);
	}

	@ParameterizedTest
	@ValueSource(strings = { "admin", "ADMIN", "app", "parent", "api", "www", "platform", "classos" })
	@DisplayName("Slug dành riêng bị từ chối SLUG_UNAVAILABLE")
	void shouldRejectReservedSlug(String raw) {
		assertThatThrownBy(() -> SlugPolicy.normalizeAndValidate(raw))
				.isInstanceOfSatisfying(ApiException.class,
						e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.SLUG_UNAVAILABLE));
	}

}
