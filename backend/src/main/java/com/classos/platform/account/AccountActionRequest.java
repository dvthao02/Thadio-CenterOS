package com.classos.platform.account;

import com.classos.audit.ReasonCode;

import jakarta.validation.constraints.NotNull;

/** Lý do là mã cố định để audit không chứa dữ liệu cá nhân. */
public record AccountActionRequest(@NotNull ReasonCode reason) {
}
