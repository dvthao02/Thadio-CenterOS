package com.classos.platform.identity;

import java.util.UUID;

/** Thông tin tài khoản trả về client. Không có trạng thái nội bộ, version hay bất kỳ thông tin mật khẩu nào. */
public record UserResponse(UUID id, String displayName, String email, String phone) {
}
