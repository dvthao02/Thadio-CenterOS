package com.classos.management.settings;

import java.time.LocalDate;

/** Gói dịch vụ đang áp dụng và mức dùng. {@code state}: TRIAL, ACTIVE, EXPIRED (quá hạn, về gói miễn phí) hoặc NONE (không có thuê bao đang hoạt động, gói miễn phí); {@code studentLimit} null = không giới hạn. */
public record PlanUsageResponse(String planCode, String planName, String state, LocalDate endsOn, Long daysLeft, Integer studentLimit, long activeStudents) {
}
