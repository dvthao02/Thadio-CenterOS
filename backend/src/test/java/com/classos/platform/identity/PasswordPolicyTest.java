package com.classos.platform.identity;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.classos.common.error.ApiException;
import com.classos.common.error.ErrorCode;

class PasswordPolicyTest {

	@Test
	@DisplayName("Mật khẩu 8 ký tự được chấp nhận")
	void shouldAcceptPasswordWhenAtMinimumLength() {
		assertThatCode(() -> PasswordPolicy.validate("12345678")).doesNotThrowAnyException();
	}

	@Test
	@DisplayName("Mật khẩu ngắn hơn 8 ký tự bị từ chối")
	void shouldRejectPasswordWhenTooShort() {
		assertThatThrownBy(() -> PasswordPolicy.validate("1234567"))
				.isInstanceOfSatisfying(ApiException.class,
						e -> org.assertj.core.api.Assertions.assertThat(e.getErrorCode()).isEqualTo(ErrorCode.VALIDATION_FAILED));
	}

	@Test
	@DisplayName("Mật khẩu đúng 72 byte được chấp nhận, 73 byte bị từ chối")
	void shouldEnforceBcryptByteLimit() {
		assertThatCode(() -> PasswordPolicy.validate("a".repeat(72))).doesNotThrowAnyException();
		assertThatThrownBy(() -> PasswordPolicy.validate("a".repeat(73))).isInstanceOf(ApiException.class);
	}

	@Test
	@DisplayName("Giới hạn tính theo byte UTF-8, không theo số ký tự")
	void shouldCountBytesNotCharacters() {
		// 'ệ' chiếm 3 byte UTF-8: 25 ký tự = 75 byte > 72.
		assertThatThrownBy(() -> PasswordPolicy.validate("ệ".repeat(25))).isInstanceOf(ApiException.class);
	}

	@Test
	@DisplayName("Null bị từ chối")
	void shouldRejectNullPassword() {
		assertThatThrownBy(() -> PasswordPolicy.validate(null)).isInstanceOf(ApiException.class);
	}

}
