package com.classos.management.shared;

import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Ghi CSV an toàn cho Excel: UTF-8 có BOM (để tiếng Việt không vỡ), xuống dòng CRLF, bao dấu nháy khi có dấu phẩy/nháy/xuống dòng, và chống
 * "CSV injection" (ô văn bản bắt đầu bằng = + - @ hoặc tab/CR bị thêm dấu nháy đơn đứng trước để Excel không coi là công thức).
 * Ô số (tiền, số đếm) truyền vào qua {@link #number(String)} để KHÔNG bị thêm dấu nháy ở số âm.
 */
public final class CsvWriter {

	public record Number(String text) {
	}

	private static final byte[] BOM = { (byte) 0xEF, (byte) 0xBB, (byte) 0xBF };

	private final StringBuilder out = new StringBuilder();

	public static Number number(String text) {
		return new Number(text);
	}

	public CsvWriter row(List<?> cells) {
		for (int i = 0; i < cells.size(); i++) {
			if (i > 0) {
				out.append(',');
			}
			out.append(cell(cells.get(i)));
		}
		out.append("\r\n");
		return this;
	}

	public byte[] toBytes() {
		byte[] body = out.toString().getBytes(StandardCharsets.UTF_8);
		byte[] result = new byte[BOM.length + body.length];
		System.arraycopy(BOM, 0, result, 0, BOM.length);
		System.arraycopy(body, 0, result, BOM.length, body.length);
		return result;
	}

	static String cell(Object value) {
		if (value == null) {
			return "";
		}
		if (value instanceof Number number) {
			return number.text();
		}
		String text = value.toString();
		if (!text.isEmpty() && "=+-@\t\r".indexOf(text.charAt(0)) >= 0) {
			text = "'" + text;
		}
		if (text.indexOf(',') >= 0 || text.indexOf('"') >= 0 || text.indexOf('\n') >= 0 || text.indexOf('\r') >= 0 || text.startsWith("'")) {
			return '"' + text.replace("\"", "\"\"") + '"';
		}
		return text;
	}

}
