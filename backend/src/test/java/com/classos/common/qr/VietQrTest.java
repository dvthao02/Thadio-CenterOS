package com.classos.common.qr;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class VietQrTest {

	@Test
	@DisplayName("CRC-16/CCITT-FALSE đúng vector chuẩn: \"123456789\" → 29B1")
	void shouldComputeStandardCrcCheckValue() {
		assertThat(VietQr.crc16("123456789")).isEqualTo("29B1");
	}

	@Test
	@DisplayName("Chuỗi VietQR đúng cấu trúc EMV: tag, độ dài, BIN, số tài khoản, số tiền, nội dung, mã nước và CRC khớp")
	void shouldBuildWellFormedPayload() {
		String payload = VietQr.payload("970415", "113366668888", 200000, "HD2026000012");
		Map<String, String> top = parse(payload);
		assertThat(top.keySet()).containsExactly("00", "01", "38", "53", "54", "58", "62", "63");
		assertThat(top.get("00")).isEqualTo("01");
		assertThat(top.get("01")).isEqualTo("12");
		assertThat(top.get("53")).isEqualTo("704");
		assertThat(top.get("54")).isEqualTo("200000");
		assertThat(top.get("58")).isEqualTo("VN");

		Map<String, String> napas = parse(top.get("38"));
		assertThat(napas.get("00")).isEqualTo("A000000727");
		assertThat(napas.get("02")).isEqualTo("QRIBFTTA");
		Map<String, String> beneficiary = parse(napas.get("01"));
		assertThat(beneficiary.get("00")).isEqualTo("970415");
		assertThat(beneficiary.get("01")).isEqualTo("113366668888");
		assertThat(parse(top.get("62")).get("08")).isEqualTo("HD2026000012");

		assertThat(payload).endsWith("6304" + top.get("63"));
		assertThat(top.get("63")).isEqualTo(VietQr.crc16(payload.substring(0, payload.length() - 4)));
	}

	@Test
	@DisplayName("Nội dung chuyển khoản: bỏ dấu tiếng Việt, ký tự lạ thành dấu cách, cắt 25 ký tự; rỗng thì không có tag 62")
	void shouldSanitizeNote() {
		assertThat(VietQr.sanitizeNote("Nguyễn Đức Anh – học phí #3")).isEqualTo("Nguyen Duc Anh hoc phi 3");
		assertThat(VietQr.sanitizeNote("A".repeat(40))).hasSize(25);
		assertThat(VietQr.sanitizeNote(null)).isEmpty();
		assertThat(parse(VietQr.payload("970415", "113366668888", 1000, "  ")).keySet()).doesNotContain("62");
	}

	@Test
	@DisplayName("Đầu vào sai bị từ chối: BIN không phải 6 số, số tài khoản có ký tự lạ, tiền không dương")
	void shouldRejectInvalidInput() {
		assertThatThrownBy(() -> VietQr.payload("12345", "113366668888", 1000, "x")).isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> VietQr.payload("970415", "1133 6666", 1000, "x")).isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> VietQr.payload("970415", "1".repeat(20), 1000, "x")).isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> VietQr.payload("970415", "113366668888", 0, "x")).isInstanceOf(IllegalArgumentException.class);
		assertThatThrownBy(() -> VietQr.payload("970415", "113366668888", -5, "x")).isInstanceOf(IllegalArgumentException.class);
	}

	@Test
	@DisplayName("QrSvg vẽ ra SVG hợp lệ cho một chuỗi VietQR")
	void shouldRenderSvg() {
		String svg = new String(QrSvg.render(VietQr.payload("970415", "113366668888", 1000, "x")), java.nio.charset.StandardCharsets.UTF_8);
		assertThat(svg).startsWith("<svg").contains("viewBox").endsWith("</svg>");
	}

	/** Tách một cấp TLV: id(2) + độ dài(2) + giá trị. */
	private static Map<String, String> parse(String tlv) {
		Map<String, String> fields = new LinkedHashMap<>();
		int i = 0;
		while (i < tlv.length()) {
			String id = tlv.substring(i, i + 2);
			int length = Integer.parseInt(tlv.substring(i + 2, i + 4));
			fields.put(id, tlv.substring(i + 4, i + 4 + length));
			i += 4 + length;
		}
		return fields;
	}

}
