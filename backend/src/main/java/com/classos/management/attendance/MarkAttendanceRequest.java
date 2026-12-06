package com.classos.management.attendance;

import java.util.List;
import java.util.UUID;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Điểm danh hàng loạt: mỗi ghi danh tối đa một lần trong một yêu cầu; gửi lại cùng nội dung là idempotent. */
public record MarkAttendanceRequest(@NotEmpty @Size(max = 500) List<@Valid @NotNull Mark> marks) {

	public record Mark(@NotNull UUID enrollmentId, @NotNull AttendanceStatus status, @Size(max = 300) String note) {
	}

}
