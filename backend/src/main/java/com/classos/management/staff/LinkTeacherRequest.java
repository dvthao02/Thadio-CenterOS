package com.classos.management.staff;

import java.util.UUID;

/** {@code teacherId} vắng/null nghĩa là gỡ liên kết giữa tài khoản và hồ sơ giáo viên. */
public record LinkTeacherRequest(UUID teacherId) {
}
