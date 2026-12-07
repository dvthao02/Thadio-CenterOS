package com.classos.management.dataimport;

import java.util.List;

/**
 * Kết quả xem trước hoặc nhập thật. {@code status} từng dòng: OK (sẽ tạo/đã tạo), DUPLICATE (trùng học viên đã có hoặc trùng dòng trước trong tệp, bỏ qua),
 * ERROR (không hợp lệ, bỏ qua nếu {@code skipInvalid}).
 */
public record StudentImportResponse(boolean committed, int totalRows, int okRows, int duplicateRows, int errorRows, Counts counts, List<String> ignoredColumns,
		List<RowResult> rows) {

	/** Số bản ghi sẽ tạo (xem trước) hoặc đã tạo (nhập thật). */
	public record Counts(int students, int guardians, int guardianLinks, int enrollments) {
	}

	public record RowResult(int row, String status, String fullName, List<String> messages, String guardian, String className) {
	}

}
