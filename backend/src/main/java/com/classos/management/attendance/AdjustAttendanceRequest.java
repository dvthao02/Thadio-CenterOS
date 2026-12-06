package com.classos.management.attendance;

import java.util.List;

import com.classos.management.attendance.MarkAttendanceRequest.Mark;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Điều chỉnh sau khi chốt buổi: bắt buộc có lý do; mỗi thay đổi thật sự được ghi audit. */
public record AdjustAttendanceRequest(@NotBlank @Size(max = 500) String reason,
		@NotEmpty @Size(max = 500) List<@Valid @NotNull Mark> marks) {
}
