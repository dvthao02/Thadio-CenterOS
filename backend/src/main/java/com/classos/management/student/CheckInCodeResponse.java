package com.classos.management.student;

import java.util.UUID;

/** {@code payload} là chuỗi đưa vào mã QR trên thẻ học viên; màn hình điểm danh quét ra chuỗi này và gửi {@code code} lên server. */
public record CheckInCodeResponse(UUID studentId, String studentName, String code, String payload) {

	public static final String PAYLOAD_PREFIX = "classos:checkin:";

	public static CheckInCodeResponse of(UUID studentId, String studentName, String code) {
		return new CheckInCodeResponse(studentId, studentName, code, PAYLOAD_PREFIX + code);
	}

}
