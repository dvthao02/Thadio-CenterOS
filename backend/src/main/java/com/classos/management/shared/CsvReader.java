package com.classos.management.shared;

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import com.classos.common.error.ApiException;
import com.classos.common.error.ErrorCode;

/**
 * Đọc CSV (RFC 4180) từ tệp do người dùng tải lên: UTF-8 (BOM tùy chọn), tự nhận dấu phân cách {@code ,} hoặc {@code ;} (Excel tiếng Việt xuất {@code ;}),
 * ô trong nháy kép có thể chứa dấu phân cách, nháy kép đôi và xuống dòng. Bỏ qua dòng trống. Giới hạn số dòng để không nạp vô hạn vào bộ nhớ.
 */
public final class CsvReader {

	private CsvReader() {
	}

	public record Table(List<String> header, List<Row> rows) {
	}

	/** {@code number} là số dòng trong tệp gốc (dòng tiêu đề là 1) để báo lỗi đúng chỗ. */
	public record Row(int number, List<String> cells) {
	}

	public static Table read(byte[] content, int maxRows) {
		String text = decode(content);
		char delimiter = detectDelimiter(text);
		List<Row> all = new ArrayList<>();
		List<String> cells = new ArrayList<>();
		StringBuilder cell = new StringBuilder();
		boolean quoted = false;
		boolean wasQuoted = false;
		int line = 1;
		int rowLine = 1;
		for (int i = 0; i < text.length(); i++) {
			char c = text.charAt(i);
			if (quoted) {
				if (c == '"') {
					if (i + 1 < text.length() && text.charAt(i + 1) == '"') {
						cell.append('"');
						i++;
					}
					else {
						quoted = false;
					}
				}
				else {
					if (c == '\n') {
						line++;
					}
					cell.append(c);
				}
				continue;
			}
			if (c == '"' && cell.isEmpty() && !wasQuoted) {
				quoted = true;
				wasQuoted = true;
			}
			else if (c == delimiter) {
				cells.add(cell.toString());
				cell.setLength(0);
				wasQuoted = false;
			}
			else if (c == '\n' || c == '\r') {
				if (c == '\r' && i + 1 < text.length() && text.charAt(i + 1) == '\n') {
					i++;
				}
				cells.add(cell.toString());
				cell.setLength(0);
				wasQuoted = false;
				addRow(all, cells, rowLine, maxRows);
				cells = new ArrayList<>();
				line++;
				rowLine = line;
			}
			else {
				cell.append(c);
			}
		}
		if (quoted) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "Tệp CSV có dấu nháy kép chưa đóng.");
		}
		if (!cell.isEmpty() || !cells.isEmpty()) {
			cells.add(cell.toString());
			addRow(all, cells, rowLine, maxRows);
		}
		if (all.isEmpty()) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "Tệp CSV trống.");
		}
		Row header = all.get(0);
		return new Table(header.cells().stream().map(String::strip).toList(), all.subList(1, all.size()));
	}

	private static void addRow(List<Row> rows, List<String> cells, int number, int maxRows) {
		if (cells.stream().allMatch(value -> value.isBlank())) {
			return;
		}
		if (rows.size() > maxRows) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "Tệp có quá " + maxRows + " dòng dữ liệu. Hãy chia nhỏ tệp.");
		}
		rows.add(new Row(number, cells));
	}

	private static String decode(byte[] content) {
		int offset = content.length >= 3 && content[0] == (byte) 0xEF && content[1] == (byte) 0xBB && content[2] == (byte) 0xBF ? 3 : 0;
		try {
			return StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT)
					.decode(ByteBuffer.wrap(content, offset, content.length - offset)).toString();
		}
		catch (CharacterCodingException e) {
			throw new ApiException(ErrorCode.VALIDATION_FAILED, "Tệp phải mã hóa UTF-8. Trong Excel chọn Save As > CSV UTF-8.");
		}
	}

	/** Dấu phân cách thường dùng nhất ngoài nháy ở dòng đầu tiên: {@code ;} nếu nhiều hơn {@code ,}, ngược lại {@code ,}. */
	private static char detectDelimiter(String text) {
		int commas = 0;
		int semicolons = 0;
		boolean quoted = false;
		for (int i = 0; i < text.length(); i++) {
			char c = text.charAt(i);
			if (c == '"') {
				quoted = !quoted;
			}
			else if (!quoted) {
				if (c == '\n' || c == '\r') {
					break;
				}
				if (c == ',') {
					commas++;
				}
				else if (c == ';') {
					semicolons++;
				}
			}
		}
		return semicolons > commas ? ';' : ',';
	}

}
