package com.classos.identity.membership;

import java.util.List;

/**
 * Quyền quản trị platform của tài khoản hiện tại, chỉ để frontend ẩn/hiện chức năng (như {@link MembershipResponse}).
 * Tài khoản thường nhận danh sách rỗng. Backend vẫn kiểm quyền ở mọi request.
 */
public record PlatformAccessResponse(List<String> permissions) {
}
