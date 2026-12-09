package com.classos.platform.tenant;

import com.classos.common.error.ApiException;
import com.classos.common.error.ErrorCode;
import com.classos.identity.account.User;

/**
 * Một số điện thoại hoặc email là một tài khoản. Gõ trúng tài khoản có sẵn thì KHÔNG âm thầm cấp quyền cho nó (rất có thể gõ nhầm số của
 * người khác): người thao tác phải nói rõ đúng là người ấy. Một người làm chủ nhiều trung tâm vẫn được (BR-002).
 */
final class ExistingAccount {

	private ExistingAccount() {
	}

	static void requireConfirmed(User account, Boolean isConfirmed) {
		if (!Boolean.TRUE.equals(isConfirmed)) {
			throw new ApiException(ErrorCode.ACCOUNT_EXISTS, "Email hoặc số điện thoại này đã là tài khoản của \"" + account.getDisplayName()
					+ "\". Đúng là người đó thì tích \"Dùng tài khoản này\" rồi làm lại; không phải thì nhập số hoặc email khác.");
		}
	}

}
