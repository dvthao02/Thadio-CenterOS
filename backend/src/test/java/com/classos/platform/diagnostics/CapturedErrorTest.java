package com.classos.platform.diagnostics;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.OffsetDateTime;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.classos.common.error.SensitiveDataRedactor;

class CapturedErrorTest {

	private static final CapturedError.Context CONTEXT = new CapturedError.Context(ErrorSource.API, "1.0", OffsetDateTime.parse("2030-01-01T00:00:00Z"),
			"0123456789abcdef0123456789abcdef", "GET", "/api/v1/platform/tenants", null, null);

	private static CapturedError capture(Throwable thrown) {
		return CapturedError.fromLog(thrown, "com.classos.Probe", "Lỗi {}", "Lỗi x", null, CONTEXT);
	}

	@Test
	@DisplayName("Chỉ ra nguyên nhân gốc, vị trí trong mã ClassOS và chuỗi gọi hàm")
	void shouldLocateRootCauseInApplicationCode() {
		IllegalStateException root = new IllegalStateException("mất kết nối");
		CapturedError error = capture(new RuntimeException("bọc ngoài", root));

		assertThat(error.errorType()).isEqualTo("java.lang.IllegalStateException");
		assertThat(error.location()).startsWith("com.classos.platform.diagnostics.CapturedErrorTest.shouldLocateRootCauseInApplicationCode(CapturedErrorTest.java:");
		assertThat(error.message()).contains("mất kết nối");
		assertThat(error.stackTrace()).contains("java.lang.RuntimeException: bọc ngoài", "Caused by: java.lang.IllegalStateException", "khung thư viện");
		assertThat(error.severity()).isEqualTo("ERROR");
		assertThat(capture(new StackOverflowError()).severity()).isEqualTo("FATAL");
	}

	@Test
	@DisplayName("Cùng chỗ cùng kiểu lỗi thì gom một nhóm dù thông điệp khác; khác kiểu thì tách nhóm")
	void shouldGroupByTypeAndPlace() {
		assertThat(boom("a").fingerprint()).isEqualTo(boom("b").fingerprint());
		assertThat(capture(new IllegalArgumentException("a")).fingerprint()).isNotEqualTo(capture(new IllegalStateException("a")).fingerprint());
		assertThat(CapturedError.fromBrowser("TypeError", "Không đọc được mục 12", "TypeError: x\n    at render (page.js:10:5)", CONTEXT).fingerprint())
				.isEqualTo(CapturedError.fromBrowser("TypeError", "Không đọc được mục 99", "TypeError: x\n    at render (page.js:31:7)", CONTEXT).fingerprint());
	}

	private static CapturedError boom(String message) {
		return capture(new IllegalStateException(message));
	}

	@Test
	@DisplayName("Che email, số điện thoại, mật khẩu, token, giá trị trong lỗi PostgreSQL; giữ UUID và ngày giờ")
	void shouldRedactSensitiveValues() {
		String text = SensitiveDataRedactor.redact("""
				ERROR: duplicate key value violates unique constraint "uq_users_email"
				  Detail: Key (email)=(nguoi.that@example.com) already exists.
				Gửi cho an.nguyen@truong.edu.vn, gọi 0912345678 hoặc +84 912 345 678
				password=SieuBiMat123 token: abcDEF123 Authorization: Bearer eyJhbGciOiJIUzI1NiJ9.payload
				mã 9f8e7d6c5b4a39281706f5e4d3c2b1a09f8e7d6c id 3f2a1b4c-5d6e-7f80-91a2-b3c4d5e6f708 lúc 2026-12-08T10:15:30
				invalid input syntax for type uuid: "Nguyen Van A"
				""");

		assertThat(text).doesNotContain("nguoi.that", "an.nguyen", "0912345678", "912 345 678", "SieuBiMat123", "abcDEF123", "eyJhbGci",
				"9f8e7d6c5b4a39281706f5e4d3c2b1a09f8e7d6c", "Nguyen Van A");
		assertThat(text).contains("uq_users_email", "3f2a1b4c-5d6e-7f80-91a2-b3c4d5e6f708", "2026-12-08T10:15:30");
		assertThat(SensitiveDataRedactor.redact(null)).isNull();
	}

}
