package com.classos.platform.account;

import com.classos.identity.account.PasswordLinkService.IssuedLink;

/** {@code passwordLink} chỉ có khi vừa tạo tài khoản mới; token chỉ trả đúng một lần. */
public record CreatedAccount(AccountDetailResponse account, IssuedLink passwordLink) {
}
