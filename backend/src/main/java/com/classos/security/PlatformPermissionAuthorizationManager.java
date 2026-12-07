package com.classos.security;

import java.lang.reflect.Method;
import java.util.function.Supplier;

import org.aopalliance.intercept.MethodInvocation;
import org.springframework.aop.support.AopUtils;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.authorization.AuthorizationResult;
import org.springframework.security.core.Authentication;

import com.classos.common.error.ApiException;
import com.classos.common.error.ErrorCode;
import com.classos.common.auth.AuthenticatedUser;
import com.classos.identity.account.MfaService;
import com.classos.identity.membership.AccessService;

/** Kiểm quyền cho {@link RequirePlatformPermission}: quyền platform tách biệt hoàn toàn với quyền tenant. */
class PlatformPermissionAuthorizationManager implements AuthorizationManager<MethodInvocation> {

	private final AccessService accessService;
	private final MfaService mfaService;
	private final boolean requireMfa;

	PlatformPermissionAuthorizationManager(AccessService accessService, MfaService mfaService, boolean requireMfa) {
		this.accessService = accessService;
		this.mfaService = mfaService;
		this.requireMfa = requireMfa;
	}

	@Override
	public AuthorizationResult authorize(Supplier<? extends Authentication> authentication, MethodInvocation invocation) {
		AuthenticatedUser user = AuthenticatedUsers.from(authentication.get());
		Method method = AopUtils.getMostSpecificMethod(invocation.getMethod(), invocation.getThis().getClass());
		RequirePlatformPermission required = AnnotatedElementUtils.findMergedAnnotation(method, RequirePlatformPermission.class);
		if (required == null) {
			throw new IllegalStateException("Thiếu @RequirePlatformPermission trên " + method);
		}
		if (!accessService.hasPlatformPermission(user.userId(), required.value())) {
			throw new ApiException(ErrorCode.ACCESS_DENIED, "Bạn không có quyền thực hiện thao tác này.");
		}
		// Đã có quyền nhưng chưa bật MFA: chặn nếu hệ thống yêu cầu. Kiểm sau quyền để người không phải admin chỉ thấy ACCESS_DENIED.
		// Phiên của tài khoản đã bật MFA luôn đã qua mã thứ hai khi đăng nhập (login bắt buộc mã).
		if (requireMfa && !mfaService.isEnabled(user.userId())) {
			throw new ApiException(ErrorCode.MFA_ENROLLMENT_REQUIRED, "Hãy bật xác thực hai lớp trong tài khoản của bạn để dùng chức năng quản trị.");
		}
		return new AuthorizationDecision(true);
	}

}
