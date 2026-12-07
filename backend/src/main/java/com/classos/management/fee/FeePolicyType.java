package com.classos.management.fee;

/**
 * Cách tính: {@code PER_SESSION} = mức cho mỗi buổi tính phí; {@code MONTHLY} = mức cố định mỗi tháng;
 * {@code COURSE} = trọn khóa, thu một lần trong kỳ bắt đầu gán chính sách, các buổi học sau đó không tính thêm;
 * {@code PACKAGE} = gói/combo {@code sessionsCount} buổi trả một lần (thu trong kỳ bắt đầu gán), học vượt số buổi chỉ cảnh báo, không tự tính tiền.
 */
public enum FeePolicyType {
	PER_SESSION, MONTHLY, COURSE, PACKAGE
}
