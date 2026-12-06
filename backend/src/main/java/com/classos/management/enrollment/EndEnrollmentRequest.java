package com.classos.management.enrollment;

import java.time.LocalDate;

/** {@code effectiveTo} vắng thì là hôm nay; không được trước ngày bắt đầu hiệu lực. Body có thể bỏ trống. */
public record EndEnrollmentRequest(LocalDate effectiveTo) {
}
