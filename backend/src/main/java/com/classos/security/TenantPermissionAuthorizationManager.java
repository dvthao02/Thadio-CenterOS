package com.classos.security;

import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.util.UUID;
import java.util.function.Supplier;

import org.aopalliance.intercept.MethodInvocation;
import org.springframework.aop.support.AopUtils;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.authorization.AuthorizationResult;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;

import com.classos.identity.access.AccessContext;
import com.classos.common.error.ApiException;
import com.classos.common.error.ErrorCode;
import com.classos.common.auth.AuthenticatedUser;
import com.classos.identity.membership.AccessService;

/**
 * Kiểm quyền cho {@link RequireTenantPermission}. {@code tenantId} chỉ lấy từ đường dẫn rồi đối chiếu với membership trong DB;
 * không bao giờ tin schema, role hay tenant do client gửi ở header hay body.
 */
class TenantPermissionAuthorizationManager implements AuthorizationManager<MethodInvocation> {

	private final AccessService accessService;

	TenantPermissionAuthorizationManager(AccessService accessService) {
		this.accessService = accessService;
	}

	@Override
	public AuthorizationResult authorize(Supplier<? extends Authentication> authentication, MethodInvocation invocation) {
		AuthenticatedUser user = AuthenticatedUsers.from(authentication.get());
		Method method = AopUtils.getMostSpecificMethod(invocation.getMethod(), invocation.getThis().getClass());
		RequireTenantPermission required = AnnotatedElementUtils.findMergedAnnotation(method, RequireTenantPermission.class);
		if (required == null) {
			throw new IllegalStateException("Thiếu @RequireTenantPermission trên " + method);
		}
		UUID tenantId = tenantIdOf(method, invocation.getArguments());

		// Ném ApiException (404/403) thay vì trả false để phân biệt được "không thấy tổ chức" và "thiếu quyền".
		AccessContext context = accessService.loadTenantAccess(user.userId(), tenantId, required.value());
		if (!context.has(required.value())) {
			throw new ApiException(ErrorCode.ACCESS_DENIED, "Bạn không có quyền thực hiện thao tác này.");
		}
		RequestContextHolder.currentRequestAttributes().setAttribute(
				AccessContext.REQUEST_ATTRIBUTE, context, RequestAttributes.SCOPE_REQUEST);
		return new AuthorizationDecision(true);
	}

	private static UUID tenantIdOf(Method method, Object[] arguments) {
		Parameter[] parameters = method.getParameters();
		for (int i = 0; i < parameters.length; i++) {
			PathVariable pathVariable = parameters[i].getAnnotation(PathVariable.class);
			if (pathVariable != null && "tenantId".equals(nameOf(pathVariable, parameters[i])) && arguments[i] instanceof UUID id) {
				return id;
			}
		}
		// Cấu hình sai: đóng cửa (500) thay vì cho qua.
		throw new IllegalStateException("Handler thiếu @PathVariable(\"tenantId\") UUID: " + method);
	}

	private static String nameOf(PathVariable pathVariable, Parameter parameter) {
		if (!pathVariable.value().isEmpty()) {
			return pathVariable.value();
		}
		return pathVariable.name().isEmpty() ? parameter.getName() : pathVariable.name();
	}

}
