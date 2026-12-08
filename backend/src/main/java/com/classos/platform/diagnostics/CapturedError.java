package com.classos.platform.diagnostics;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.OffsetDateTime;
import java.util.HexFormat;
import java.util.UUID;
import java.util.regex.Pattern;

import com.classos.common.error.SensitiveDataRedactor;

/** Một lần lỗi đã được che dữ liệu nhạy cảm và cắt theo giới hạn cột, sẵn sàng để lưu. */
public record CapturedError(String fingerprint, ErrorSource source, String severity, String errorType, String message, String location,
		String stackTrace, String appVersion, OffsetDateTime occurredAt, String traceId, String requestMethod, String requestPath,
		UUID userId, UUID tenantId) {

	private static final int MAX_FRAMES = 60;
	private static final int MAX_LIBRARY_FRAMES = 4;
	private static final int MAX_CAUSES = 5;
	private static final String APP_PACKAGE = "com.classos.";
	private static final Pattern NUMBERS = Pattern.compile("\\d+");

	/** Ngữ cảnh của lần lỗi; mọi trường có thể null trừ thời điểm và phiên bản. */
	public record Context(ErrorSource source, String appVersion, OffsetDateTime occurredAt, String traceId, String requestMethod,
			String requestPath, UUID userId, UUID tenantId) {
	}

	/**
	 * @param thrown lỗi bắt được, có thể null khi chỉ có dòng log ERROR
	 * @param logger tên logger đã ghi
	 * @param template câu log chưa thay tham số (để gom nhóm)
	 * @param logMessage câu log đã thay tham số
	 */
	static CapturedError fromLog(Throwable thrown, String logger, String template, String logMessage, StackTraceElement caller, Context context) {
		if (thrown == null) {
			String location = caller == null ? logger : frame(caller);
			return of(context, "ERROR", logger, logMessage, location, null, logger + "|" + template);
		}
		Throwable root = rootCause(thrown);
		StackTraceElement origin = applicationFrame(thrown);
		String location = origin == null ? caller == null ? logger : frame(caller) : frame(origin);
		String type = root.getClass().getName();
		String message = logMessage + ": " + (root.getMessage() == null ? "(không có thông điệp)" : root.getMessage());
		// Không dùng số dòng để gom nhóm: sửa mã ở chỗ khác trong cùng file không được biến lỗi cũ thành lỗi mới.
		String place = origin == null ? logger : origin.getClassName() + "#" + origin.getMethodName();
		return of(context, thrown instanceof Error || root instanceof Error ? "FATAL" : "ERROR", type, message, location,
				stack(thrown), type + "|" + place);
	}

	/** Lỗi do trình duyệt gửi lên: mọi trường là văn bản không đáng tin. */
	static CapturedError fromBrowser(String errorType, String message, String stack, Context context) {
		String type = errorType == null || errorType.isBlank() ? "Error" : errorType.strip();
		String firstFrame = stack == null ? ""
				: stack.lines().map(String::strip).filter(line -> line.startsWith("at ") || line.contains("@")).findFirst().orElse("");
		String grouping = type + "|" + NUMBERS.matcher(message).replaceAll("0") + "|" + NUMBERS.matcher(firstFrame).replaceAll("0");
		return of(context, "ERROR", type, message, firstFrame.isEmpty() ? context.requestPath() : firstFrame, stack, grouping);
	}

	private static CapturedError of(Context context, String severity, String type, String message, String location, String stack, String grouping) {
		return new CapturedError(sha256(context.source() + "|" + grouping), context.source(), severity, cut(type, 300),
				cut(SensitiveDataRedactor.redact(message), 1000), cut(SensitiveDataRedactor.redact(location), 500),
				cut(SensitiveDataRedactor.redact(stack), 12000), context.appVersion(), context.occurredAt(), context.traceId(),
				context.requestMethod(), cut(SensitiveDataRedactor.redact(context.requestPath()), 300), context.userId(), context.tenantId());
	}

	private static Throwable rootCause(Throwable thrown) {
		Throwable current = thrown;
		for (int i = 0; i < 20 && current.getCause() != null && current.getCause() != current; i++) {
			current = current.getCause();
		}
		return current;
	}

	/** Khung đầu tiên thuộc mã của mình, ưu tiên nguyên nhân sâu nhất. */
	private static StackTraceElement applicationFrame(Throwable thrown) {
		StackTraceElement found = null;
		Throwable current = thrown;
		for (int i = 0; i < 20 && current != null; i++) {
			for (StackTraceElement element : current.getStackTrace()) {
				if (element.getClassName().startsWith(APP_PACKAGE)) {
					found = element;
					break;
				}
			}
			current = current.getCause() == current ? null : current.getCause();
		}
		return found;
	}

	/** Chuỗi gọi hàm: giữ mọi khung của ClassOS, rút gọn khung thư viện. */
	private static String stack(Throwable thrown) {
		StringBuilder text = new StringBuilder();
		Throwable current = thrown;
		for (int cause = 0; cause < MAX_CAUSES && current != null; cause++) {
			text.append(cause == 0 ? "" : "Caused by: ").append(current.getClass().getName());
			if (current.getMessage() != null) {
				text.append(": ").append(current.getMessage());
			}
			text.append('\n');
			int printed = 0;
			int library = 0;
			int skipped = 0;
			for (StackTraceElement element : current.getStackTrace()) {
				boolean isApp = element.getClassName().startsWith(APP_PACKAGE);
				if (printed < MAX_FRAMES && (isApp || library < MAX_LIBRARY_FRAMES)) {
					if (skipped > 0) {
						text.append("    ... ").append(skipped).append(" khung thư viện\n");
						skipped = 0;
					}
					text.append("    at ").append(frame(element)).append('\n');
					printed++;
					library = isApp ? 0 : library + 1;
				}
				else {
					skipped++;
				}
			}
			if (skipped > 0) {
				text.append("    ... ").append(skipped).append(" khung thư viện\n");
			}
			current = current.getCause() == current ? null : current.getCause();
		}
		return text.toString();
	}

	private static String frame(StackTraceElement element) {
		return element.getClassName() + "." + element.getMethodName() + "("
				+ (element.getFileName() == null ? "Unknown" : element.getFileName() + ":" + element.getLineNumber()) + ")";
	}

	private static String cut(String value, int max) {
		return value == null || value.length() <= max ? value : value.substring(0, max);
	}

	private static String sha256(String value) {
		try {
			return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
		}
		catch (NoSuchAlgorithmException ex) {
			throw new IllegalStateException(ex);
		}
	}

}
