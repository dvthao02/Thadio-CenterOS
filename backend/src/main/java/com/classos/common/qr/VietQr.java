package com.classos.common.qr;

import java.nio.charset.StandardCharsets;

/**
 * Chuỗi nội dung mã VietQR (chuẩn EMVCo / NAPAS 247 "chuyển nhanh đến tài khoản"): app ngân hàng quét ra sẽ điền sẵn người nhận, số tiền và nội dung.
 * Chỉ dựng chuỗi (thuần, không gọi dịch vụ ngoài); vẽ thành ảnh bằng {@link QrSvg}.
 */
public final class VietQr {

	private static final String NAPAS_AID = "A000000727";
	private static final String SERVICE_TO_ACCOUNT = "QRIBFTTA";
	private static final int MAX_NOTE_LENGTH = 25;

	private VietQr() {
	}

	/**
	 * @param bankBin mã BIN 6 chữ số của ngân hàng nhận
	 * @param accountNumber số tài khoản nhận (chữ-số, tối đa 19)
	 * @param amountVnd số tiền VND nguyên dương; QR động (có tiền) nên app ngân hàng không cho người chuyển sửa số tiền
	 * @param note nội dung chuyển khoản: chỉ chữ-số và dấu cách, tối đa 25 ký tự (phần dư bị cắt)
	 */
	public static String payload(String bankBin, String accountNumber, long amountVnd, String note) {
		if (!bankBin.matches("\\d{6}") || !accountNumber.matches("[0-9A-Za-z]{1,19}") || amountVnd <= 0 || amountVnd > 9_999_999_999L) {
			throw new IllegalArgumentException("Thông tin tài khoản hoặc số tiền không hợp lệ để dựng VietQR.");
		}
		String cleanNote = sanitizeNote(note);
		String beneficiary = tlv("00", bankBin) + tlv("01", accountNumber);
		String merchantAccount = tlv("00", NAPAS_AID) + tlv("01", beneficiary) + tlv("02", SERVICE_TO_ACCOUNT);
		StringBuilder body = new StringBuilder()
				.append(tlv("00", "01"))
				.append(tlv("01", "12"))
				.append(tlv("38", merchantAccount))
				.append(tlv("53", "704"))
				.append(tlv("54", Long.toString(amountVnd)))
				.append(tlv("58", "VN"));
		if (!cleanNote.isEmpty()) {
			body.append(tlv("62", tlv("08", cleanNote)));
		}
		body.append("6304");
		return body + crc16(body.toString());
	}

	/** Bỏ dấu tiếng Việt, đổi mọi ký tự ngoài chữ-số-dấu cách thành dấu cách rồi cắt; ngân hàng thường từ chối ký tự đặc biệt. */
	public static String sanitizeNote(String note) {
		if (note == null) {
			return "";
		}
		String plain = java.text.Normalizer.normalize(note.replace('đ', 'd').replace('Đ', 'D'), java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", "");
		String cleaned = plain.replaceAll("[^0-9A-Za-z ]", " ").replaceAll(" +", " ").strip();
		return cleaned.length() > MAX_NOTE_LENGTH ? cleaned.substring(0, MAX_NOTE_LENGTH).strip() : cleaned;
	}

	private static String tlv(String id, String value) {
		return id + String.format("%02d", value.length()) + value;
	}

	/** CRC-16/CCITT-FALSE (đa thức 0x1021, khởi tạo 0xFFFF) trên toàn chuỗi gồm cả "6304"; viết hoa 4 ký tự hex. */
	static String crc16(String text) {
		int crc = 0xFFFF;
		for (byte b : text.getBytes(StandardCharsets.US_ASCII)) {
			crc ^= (b & 0xFF) << 8;
			for (int i = 0; i < 8; i++) {
				crc = (crc & 0x8000) != 0 ? (crc << 1) ^ 0x1021 : crc << 1;
				crc &= 0xFFFF;
			}
		}
		return String.format("%04X", crc);
	}

}
