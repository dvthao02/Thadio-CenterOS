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
import com.classos.platform.identity.AuthenticatedUser;
import com.classos.platform.membership.AccessService;

/** Kiểm quyền cho {@link RequirePlatformPermission}: quyền platform tách biệt hoàn toàn với quyền tenant. */
class PlatformPermissionAuthorizationManager implements AuthorizationManager<MethodInvocation> {

	private final AccessService accessService;

	PlatformPermissionAuthorizationManager(AccessService accessService) {
		this.accessService = accessService;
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
		return new AuthorizationDecision(true);
	}

}
