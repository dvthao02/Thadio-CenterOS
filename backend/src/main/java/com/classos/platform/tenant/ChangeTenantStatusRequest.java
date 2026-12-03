package com.classos.platform.tenant;

import com.classos.platform.audit.ReasonCode;

import jakarta.validation.constraints.NotNull;

/** Lý do là mã cố định (không có văn bản tự do) để audit không chứa dữ liệu cá nhân. */
public record ChangeTenantStatusRequest(@NotNull ReasonCode reason) {
}
