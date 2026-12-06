package com.classos.management.invoice;

import java.util.UUID;

/** Cảnh báo khi tính: {@code code} ổn định (UNCLOSED_SESSIONS, ENROLLMENT_WITHOUT_FEE_POLICY, SESSIONS_WITHOUT_FEE_POLICY). */
public record InvoiceWarningResponse(String code, UUID enrollmentId, String className, int count, String message) {
}
