package com.classos.platform.tenant;

import java.security.SecureRandom;

/**
 * Sinh tên schema nội bộ: {@code tn} + 6 ký tự ngẫu nhiên {@code [a-z0-9]} (ADR-006). Dùng {@link SecureRandom},
 * tuyệt đối không lấy từ tên, slug hay bất kỳ dữ liệu nào của client. Trùng thì người gọi sinh lại.
 */
final class SchemaNameGenerator {

	static final String PREFIX = "tn";
	static final int RANDOM_LENGTH = 6;
	private static final String ALPHABET = "abcdefghijklmnopqrstuvwxyz0123456789";
	private static final SecureRandom RANDOM = new SecureRandom();

	private SchemaNameGenerator() {
	}

	static String next() {
		StringBuilder name = new StringBuilder(PREFIX);
		for (int i = 0; i < RANDOM_LENGTH; i++) {
			name.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
		}
		return name.toString();
	}

}
