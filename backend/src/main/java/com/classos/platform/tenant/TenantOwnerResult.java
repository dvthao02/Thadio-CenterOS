package com.classos.platform.tenant;

import com.classos.identity.account.PasswordLinkService.IssuedLink;

/** {@code passwordLink} chỉ có khi vừa tạo tài khoản mới cho chủ; token chỉ trả đúng một lần. */
public record TenantOwnerResult(TenantDetailResponse tenant, IssuedLink passwordLink) {
}
