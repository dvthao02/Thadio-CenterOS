package com.classos.management.attendance;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** {@code code} là mã quét từ thẻ học viên (phần sau {@code classos:checkin:}, hoặc cả chuỗi QR). {@code status} vắng thì là PRESENT; chỉ nhận PRESENT hoặc LATE. */
public record CheckInRequest(@NotBlank @Size(max = 100) String code, AttendanceStatus status) {
}
