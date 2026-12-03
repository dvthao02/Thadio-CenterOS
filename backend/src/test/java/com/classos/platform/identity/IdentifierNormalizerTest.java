package com.classos.platform.identity;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class IdentifierNormalizerTest {

	@Test
	@DisplayName("Email được cắt khoảng trắng và đổi sang chữ thường")
	void shouldLowercaseAndTrimEmailWhenValid() {
		assertThat(IdentifierNormalizer.email("  Giao.Vien@Example.COM ")).contains("giao.vien@example.com");
	}

	@ParameterizedTest
	@ValueSource(strings = { "", "   ", "khong-co-a-cong", "a@b", "a b@c.com", "@c.com", "a@@c.com" })
	@DisplayName("Email sai dạng bị từ chối")
	void shouldRejectEmailWhenMalformed(String raw) {
		assertThat(IdentifierNormalizer.email(raw)).isEmpty();
	}

	@Test
	@DisplayName("Email dài quá 254 ký tự bị từ chối")
	void shouldRejectEmailWhenTooLong() {
		String longEmail = "a".repeat(250) + "@b.vn";

		assertThat(IdentifierNormalizer.email(longEmail)).isEmpty();
	}

	@ParameterizedTest
	@ValueSource(strings = { "0901234567", "090 123 4567", "090.123.4567", "84901234567", "+84901234567", "+84 901-234-567" })
	@DisplayName("Số di động Việt Nam ở mọi cách viết thông dụng đều chuẩn hóa về +84901234567")
	void shouldNormalizeVietnamesePhoneToE164(String raw) {
		assertThat(IdentifierNormalizer.phone(raw)).contains("+84901234567");
	}

	@Test
	@DisplayName("Số nước ngoài phải viết đủ dạng +mã quốc gia")
	void shouldKeepInternationalPhoneWhenWrittenInE164() {
		assertThat(IdentifierNormalizer.phone("+14155552671")).contains("+14155552671");
	}

	@ParameterizedTest
	@ValueSource(strings = { "", "abc", "12345", "+0123456789", "090123456", "09012345678", "+" })
	@DisplayName("Số điện thoại sai dạng bị từ chối")
	void shouldRejectPhoneWhenMalformed(String raw) {
		assertThat(IdentifierNormalizer.phone(raw)).isEmpty();
	}

	@Test
	@DisplayName("Null không gây lỗi")
	void shouldReturnEmptyWhenNull() {
		assertThat(IdentifierNormalizer.email(null)).isEmpty();
		assertThat(IdentifierNormalizer.phone(null)).isEmpty();
	}

	@Test
	@DisplayName("Có ký tự @ thì coi là email")
	void shouldTreatIdentifierWithAtSignAsEmail() {
		assertThat(IdentifierNormalizer.looksLikeEmail("a@b.vn")).isTrue();
		assertThat(IdentifierNormalizer.looksLikeEmail("0901234567")).isFalse();
	}

}
