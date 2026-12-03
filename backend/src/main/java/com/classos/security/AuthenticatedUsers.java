package com.classos.security;

import org.springframework.security.core.Authentication;

import com.classos.common.error.ApiException;
import com.classos.common.error.ErrorCode;
import com.classos.platform.identity.AuthenticatedUser;

final class AuthenticatedUsers {

	private AuthenticatedUsers() {
	}

	/** Không có người dùng đã xác thực thì từ chối (401), không bao giờ cho qua. */
	static AuthenticatedUser from(Authentication authentication) {
		if (authentication != null && authentication.isAuthenticated()
				&& authentication.getPrincipal() instanceof AuthenticatedUser user) {
			return user;
		}
		throw new ApiException(ErrorCode.UNAUTHENTICATED, "Vui lòng đăng nhập.");
	}

}
