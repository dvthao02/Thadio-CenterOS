package com.classos.management.settings;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** {@code bankBin}: mã BIN 6 chữ số của ngân hàng (ví dụ 970415 VietinBank, 970436 Vietcombank, 970422 MB, 970407 Techcombank). */
public record BankAccountRequest(
		@NotBlank @Pattern(regexp = "\\d{6}", message = "Mã BIN ngân hàng gồm đúng 6 chữ số") String bankBin,
		@Size(max = 100) String bankName,
		@NotBlank @Pattern(regexp = "[0-9A-Za-z]{4,19}", message = "Số tài khoản gồm 4-19 chữ-số, không có dấu cách") String accountNumber,
		@NotBlank @Size(max = 100) String accountName) {
}
