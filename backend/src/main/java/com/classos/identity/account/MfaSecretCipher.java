package com.classos.identity.account;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.UUID;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * Mã hóa bí mật TOTP trước khi lưu DB: AES-256-GCM, IV ngẫu nhiên 12 byte mỗi lần, dữ liệu xác thực kèm (AAD) là
 * userId nên bản mã của người này không giải được nếu bị chép sang dòng của người khác. Định dạng lưu: base64(iv || ciphertext+tag).
 */
final class MfaSecretCipher {

	private static final int IV_BYTES = 12;
	private static final int TAG_BITS = 128;
	private static final SecureRandom RANDOM = new SecureRandom();

	private final SecretKeySpec key;

	/** @param base64Key khóa AES 256 bit (32 byte) mã hóa base64, ví dụ tạo bằng {@code openssl rand -base64 32}. */
	MfaSecretCipher(String base64Key) {
		byte[] raw;
		try {
			raw = Base64.getDecoder().decode(base64Key.trim());
		}
		catch (IllegalArgumentException e) {
			throw new IllegalStateException("classos.security.mfa-secret-key không phải base64 hợp lệ");
		}
		if (raw.length != 32) {
			throw new IllegalStateException("classos.security.mfa-secret-key phải giải mã ra đúng 32 byte (AES-256)");
		}
		this.key = new SecretKeySpec(raw, "AES");
	}

	String encrypt(UUID userId, String plain) {
		try {
			byte[] iv = new byte[IV_BYTES];
			RANDOM.nextBytes(iv);
			Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
			cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, iv));
			cipher.updateAAD(aad(userId));
			byte[] ct = cipher.doFinal(plain.getBytes(StandardCharsets.UTF_8));
			return Base64.getEncoder().encodeToString(ByteBuffer.allocate(iv.length + ct.length).put(iv).put(ct).array());
		}
		catch (GeneralSecurityException e) {
			throw new IllegalStateException("Không mã hóa được bí mật MFA", e);
		}
	}

	String decrypt(UUID userId, String stored) {
		try {
			byte[] all = Base64.getDecoder().decode(stored);
			Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
			cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, all, 0, IV_BYTES));
			cipher.updateAAD(aad(userId));
			return new String(cipher.doFinal(all, IV_BYTES, all.length - IV_BYTES), StandardCharsets.UTF_8);
		}
		catch (GeneralSecurityException | IllegalArgumentException e) {
			throw new IllegalStateException("Không giải mã được bí mật MFA (sai khóa hoặc dữ liệu bị thay đổi)", e);
		}
	}

	private static byte[] aad(UUID userId) {
		return userId.toString().getBytes(StandardCharsets.US_ASCII);
	}

}
