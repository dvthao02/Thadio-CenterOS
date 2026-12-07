package com.classos.identity.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class TotpTest {

	/** Bí mật ASCII "12345678901234567890" của RFC 6238, dạng base32. */
	private static final String RFC_SECRET = Totp.base32Encode("12345678901234567890".getBytes(StandardCharsets.US_ASCII));

	@Test
	@DisplayName("Khớp các test vector SHA-1 của RFC 6238 (6 chữ số cuối của mã 8 chữ số)")
	void shouldMatchRfc6238Vectors() {
		assertThat(Totp.codeAt(RFC_SECRET, 59 / 30)).isEqualTo("287082");
		assertThat(Totp.codeAt(RFC_SECRET, 1111111109L / 30)).isEqualTo("081804");
		assertThat(Totp.codeAt(RFC_SECRET, 1111111111L / 30)).isEqualTo("050471");
		assertThat(Totp.codeAt(RFC_SECRET, 1234567890L / 30)).isEqualTo("005924");
		assertThat(Totp.codeAt(RFC_SECRET, 2000000000L / 30)).isEqualTo("279037");
		assertThat(Totp.codeAt(RFC_SECRET, 20000000000L / 30)).isEqualTo("353130");
	}

	@Test
	@DisplayName("Base32 mã hóa/giải mã khứ hồi và chịu được khoảng trắng, gạch nối, chữ thường")
	void shouldRoundTripBase32() {
		byte[] raw = { 0, 1, 2, 3, (byte) 250, (byte) 255, 17, 42, 99, 100, 7 };
		String encoded = Totp.base32Encode(raw);

		assertThat(Totp.base32Decode(encoded)).isEqualTo(raw);
		assertThat(Totp.base32Decode(encoded.toLowerCase().substring(0, 4) + " " + encoded.substring(4))).isEqualTo(raw);
		assertThatThrownBy(() -> Totp.base32Decode("abc1")).isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	@DisplayName("Bí mật mới dài 32 ký tự base32 (160 bit) và khác nhau mỗi lần")
	void shouldGenerateRandomSecrets() {
		String a = Totp.newSecret();
		String b = Totp.newSecret();

		assertThat(a).matches("[A-Z2-7]{32}");
		assertThat(a).isNotEqualTo(b);
	}

	@Test
	@DisplayName("match chấp nhận lệch ±1 bước, từ chối xa hơn và mã sai định dạng")
	void shouldAcceptOnlyWithinWindow() {
		long now = 1_000_000L;

		assertThat(Totp.match(RFC_SECRET, Totp.codeAt(RFC_SECRET, now), now)).isEqualTo(now);
		assertThat(Totp.match(RFC_SECRET, Totp.codeAt(RFC_SECRET, now - 1), now)).isEqualTo(now - 1);
		assertThat(Totp.match(RFC_SECRET, Totp.codeAt(RFC_SECRET, now + 1), now)).isEqualTo(now + 1);
		assertThat(Totp.match(RFC_SECRET, Totp.codeAt(RFC_SECRET, now + 2), now)).isEqualTo(-1);
		assertThat(Totp.match(RFC_SECRET, Totp.codeAt(RFC_SECRET, now - 2), now)).isEqualTo(-1);
		assertThat(Totp.match(RFC_SECRET, "12345", now)).isEqualTo(-1);
		assertThat(Totp.match(RFC_SECRET, "abcdef", now)).isEqualTo(-1);
		assertThat(Totp.match(RFC_SECRET, null, now)).isEqualTo(-1);
	}

	@Test
	@DisplayName("Mã hóa bí mật: khứ hồi đúng, IV ngẫu nhiên, gắn với userId và không giải được khi sai khóa")
	void shouldEncryptSecretBoundToUser() {
		MfaSecretCipher cipher = new MfaSecretCipher("dGVzdC1tZmEta2V5LTMyLWJ5dGVzLWxvbmctb2shISE=");
		UUID user = UUID.randomUUID();

		String first = cipher.encrypt(user, "JBSWY3DPEHPK3PXP");
		String second = cipher.encrypt(user, "JBSWY3DPEHPK3PXP");

		assertThat(first).doesNotContain("JBSWY3DPEHPK3PXP").isNotEqualTo(second);
		assertThat(cipher.decrypt(user, first)).isEqualTo("JBSWY3DPEHPK3PXP");
		assertThatThrownBy(() -> cipher.decrypt(UUID.randomUUID(), first)).isInstanceOf(IllegalStateException.class);
		MfaSecretCipher otherKey = new MfaSecretCipher("b3RoZXIta2V5LTMyLWJ5dGVzLWxvbmctb2shISEhISE=");
		assertThatThrownBy(() -> otherKey.decrypt(user, first)).isInstanceOf(IllegalStateException.class);
		assertThatThrownBy(() -> new MfaSecretCipher("YWJj")).isInstanceOf(IllegalStateException.class);
		assertThatThrownBy(() -> new MfaSecretCipher("không phải base64!")).isInstanceOf(IllegalStateException.class);
	}

}
