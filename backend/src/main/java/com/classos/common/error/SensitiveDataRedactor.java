package com.classos.common.error;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Che dữ liệu nhạy cảm trong văn bản kỹ thuật (thông điệp lỗi, stacktrace) trước khi lưu hoặc hiển thị:
 * email, số điện thoại, mật khẩu/token/cookie, chuỗi bí mật dài và giá trị mà PostgreSQL chép vào lỗi ràng buộc.
 * Đây là lớp phòng thủ cuối; mã nghiệp vụ vẫn không được đưa dữ liệu cá nhân vào thông điệp lỗi.
 */
public final class SensitiveDataRedactor {

	private static final String HIDDEN = "[đã ẩn]";

	// PostgreSQL chép nguyên dòng dữ liệu vào "Detail:" và "Key (...)=(...)".
	private static final Pattern PG_DETAIL = Pattern.compile("(?im)^(\\s*(?:Detail|Chi tiết)\\s*:).*$");
	private static final Pattern PG_KEY = Pattern.compile("Key \\(([^)]*)\\)=\\(.*?\\)(?=\\s|\\.|$)");
	private static final Pattern PG_ROW = Pattern.compile("(?i)failing row contains \\(.*\\)");
	private static final Pattern PG_QUOTED_VALUE = Pattern.compile("(?i)(invalid input [^:\\n]*:\\s*)\"[^\"\\n]*\"");
	private static final Pattern EMAIL = Pattern.compile("[\\p{L}\\p{N}._%+-]+@[\\p{L}\\p{N}.-]+\\.\\p{L}{2,}");
	private static final Pattern BEARER = Pattern.compile("(?i)\\b(Bearer|Basic)\\s+[A-Za-z0-9._~+/=-]{8,}");
	private static final Pattern SECRET_PAIR = Pattern.compile(
			"(?i)\\b(password|passwd|pwd|secret|token|authorization|cookie|api[_-]?key|session|otp|mfacode)(\"?\\s*[=:]\\s*)(\"[^\"]*\"|[^\\s,;&}]+)");
	private static final Pattern LONG_SECRET = Pattern.compile("(?<![A-Za-z0-9_-])(?=[A-Za-z0-9_-]*\\d)[A-Za-z0-9_-]{32,}(?![A-Za-z0-9_-])");
	private static final Pattern UUID_TEXT = Pattern.compile("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}");
	private static final Pattern PHONE = Pattern.compile("(?<![\\p{L}\\p{N}_.:-])\\+?\\d(?:[ .]?\\d){8,14}(?![\\p{L}\\p{N}_-])");

	private SensitiveDataRedactor() {
	}

	/** Trả null khi đầu vào null. */
	public static String redact(String text) {
		if (text == null) {
			return null;
		}
		String result = PG_DETAIL.matcher(text).replaceAll("$1 " + HIDDEN);
		result = PG_KEY.matcher(result).replaceAll("Key ($1)=(" + HIDDEN + ")");
		result = PG_ROW.matcher(result).replaceAll("Failing row contains " + HIDDEN);
		result = PG_QUOTED_VALUE.matcher(result).replaceAll("$1\"" + HIDDEN + "\"");
		result = BEARER.matcher(result).replaceAll("$1 " + HIDDEN);
		result = SECRET_PAIR.matcher(result).replaceAll("$1$2" + HIDDEN);
		result = EMAIL.matcher(result).replaceAll("[email]");
		result = hideLongSecrets(result);
		return PHONE.matcher(result).replaceAll("[số]");
	}

	/** Chuỗi ngẫu nhiên dài (token, mã băm) bị che; UUID giữ lại vì cần để tìm đúng bản ghi. */
	private static String hideLongSecrets(String text) {
		Matcher matcher = LONG_SECRET.matcher(text);
		StringBuilder result = new StringBuilder();
		while (matcher.find()) {
			String found = matcher.group();
			matcher.appendReplacement(result, Matcher.quoteReplacement(UUID_TEXT.matcher(found).matches() ? found : HIDDEN));
		}
		matcher.appendTail(result);
		return result.toString();
	}

}
