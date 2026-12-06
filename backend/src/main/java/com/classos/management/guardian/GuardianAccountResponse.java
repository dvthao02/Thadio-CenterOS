package com.classos.management.guardian;

import java.util.UUID;

/** {@code linked=false}: người giám hộ chưa có tài khoản đăng nhập (các trường còn lại null). {@code createdAccount} chỉ có ý nghĩa ngay sau khi cấp. */
public record GuardianAccountResponse(UUID guardianId, boolean linked, UUID userId, String displayName, String email, String phone, Boolean createdAccount) {
}
