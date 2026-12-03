package com.classos.security;

import java.util.function.Supplier;

import org.aopalliance.intercept.MethodInvocation;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.authorization.AuthorizationResult;
import org.springframework.security.core.Authentication;

/**
 * Advisor hạ tầng được tạo rất sớm nên không được kéo theo bean nghiệp vụ (AccessService, mapper...).
 * Bộ kiểm quyền thật chỉ được dựng ở lần dùng đầu tiên.
 */
class LazyAuthorizationManager implements AuthorizationManager<MethodInvocation> {

	private final Supplier<AuthorizationManager<MethodInvocation>> factory;
	private volatile AuthorizationManager<MethodInvocation> delegate;

	LazyAuthorizationManager(Supplier<AuthorizationManager<MethodInvocation>> factory) {
		this.factory = factory;
	}

	@Override
	public AuthorizationResult authorize(Supplier<? extends Authentication> authentication, MethodInvocation invocation) {
		AuthorizationManager<MethodInvocation> manager = delegate;
		if (manager == null) {
			manager = factory.get();
			delegate = manager;
		}
		return manager.authorize(authentication, invocation);
	}

}
