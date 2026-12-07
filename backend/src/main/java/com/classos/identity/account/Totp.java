package com.classos.identity.account;

import java.nio.ByteBuffer;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * TOTP theo RFC 6238 (HMAC-SHA1, 6 chữ số, bước 30 giây) — tham số mặc định mà Google Authenticator, Microsoft Authenticator,
 * Authy... đều hỗ trợ. Không dùng thư viện ngoài: thuật toán ngắn, đã có test vector chuẩn của RFC.
 */
final class Totp {

	static final int DIGITS = 6;
	static final long STEP_SECONDS = 30;
	/** Chấp nhận lệch đồng hồ ±1 bước (±30 giây). */
	private static final int WINDOW = 1;
	private static final String BASE32 = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567";
	private static final SecureRandom RANDOM = new SecureRandom();

	private Totp() {
	}

	/** Bí mật ngẫu nhiên 160 bit (khuyến nghị của RFC 4226), mã hóa base32 không đệm để nhập vào ứng dụng xác thực. */
	static String newSecret() {
		byte[] raw = new byte[20];
		RANDOM.nextBytes(raw);
		return base32Encode(raw);
	}

	static long stepAt(long epochSeconds) {
		return epochSeconds / STEP_SECONDS;
	}

	/** Mã tại một bước thời gian cụ thể. */
	static String codeAt(String base32Secret, long step) {
		try {
			Mac mac = Mac.getInstance("HmacSHA1");
			mac.init(new SecretKeySpec(base32Decode(base32Secret), "HmacSHA1"));
			byte[] hash = mac.doFinal(ByteBuffer.allocate(8).putLong(step).array());
			int offset = hash[hash.length - 1] & 0x0f;
			int binary = ((hash[offset] & 0x7f) << 24) | ((hash[offset + 1] & 0xff) << 16)
					| ((hash[offset + 2] & 0xff) << 8) | (hash[offset + 3] & 0xff);
			int otp = binary % 1_000_000;
			return String.format("%0" + DIGITS + "d", otp);
		}
		catch (GeneralSecurityException e) {
			throw new IllegalStateException("HMAC-SHA1 không khả dụng", e);
		}
	}

	/**
	 * Tìm bước thời gian khớp mã trong cửa sổ ±1 quanh {@code nowStep}. Trả bước khớp, hoặc -1 nếu không khớp.
	 * So sánh toàn bộ các bước (không thoát sớm) để thời gian xử lý không lộ bước nào khớp.
	 */
	static long match(String base32Secret, String code, long nowStep) {
		if (code == null || !code.matches("[0-9]{" + DIGITS + "}")) {
			return -1;
		}
		long matched = -1;
		for (long step = nowStep - WINDOW; step <= nowStep + WINDOW; step++) {
			if (step >= 0 && constantTimeEquals(codeAt(base32Secret, step), code)) {
				matched = step;
			}
		}
		return matched;
	}

	private static boolean constantTimeEquals(String a, String b) {
		return java.security.MessageDigest.isEqual(a.getBytes(java.nio.charset.StandardCharsets.US_ASCII),
				b.getBytes(java.nio.charset.StandardCharsets.US_ASCII));
	}

	static String base32Encode(byte[] data) {
		StringBuilder out = new StringBuilder((data.length * 8 + 4) / 5);
		int buffer = 0;
		int bits = 0;
		for (byte b : data) {
			buffer = (buffer << 8) | (b & 0xff);
			bits += 8;
			while (bits >= 5) {
				out.append(BASE32.charAt((buffer >> (bits - 5)) & 0x1f));
				bits -= 5;
			}
		}
		if (bits > 0) {
			out.append(BASE32.charAt((buffer << (5 - bits)) & 0x1f));
		}
		return out.toString();
	}

	static byte[] base32Decode(String text) {
		String clean = text.replace(" ", "").replace("-", "").toUpperCase(java.util.Locale.ROOT);
		byte[] out = new byte[clean.length() * 5 / 8];
		int buffer = 0;
		int bits = 0;
		int index = 0;
		for (int i = 0; i < clean.length(); i++) {
			int value = BASE32.indexOf(clean.charAt(i));
			if (value < 0) {
				throw new IllegalArgumentException("Ký tự base32 không hợp lệ");
			}
			buffer = (buffer << 5) | value;
			bits += 5;
			if (bits >= 8) {
				out[index++] = (byte) ((buffer >> (bits - 8)) & 0xff);
				bits -= 8;
			}
		}
		return out;
	}

}
