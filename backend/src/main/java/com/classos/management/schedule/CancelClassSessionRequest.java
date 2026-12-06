package com.classos.management.schedule;

import jakarta.validation.constraints.Size;

/** Lý do hủy tùy chọn. */
public record CancelClassSessionRequest(@Size(max = 500) String reason) {
}
