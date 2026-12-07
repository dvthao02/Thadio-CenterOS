package com.classos.security;

import org.springframework.aop.Advisor;
import org.springframework.aop.support.annotation.AnnotationMatchingPointcut;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.context.annotation.Role;
import org.springframework.security.authorization.method.AuthorizationInterceptorsOrder;
import org.springframework.security.authorization.method.AuthorizationManagerBeforeMethodInterceptor;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;

import com.classos.identity.account.AuthProperties;
import com.classos.identity.account.MfaService;
import com.classos.identity.membership.AccessService;

/** Gắn kiểm quyền vào mọi method có {@link RequireTenantPermission} hoặc {@link RequirePlatformPermission}. */
@Configuration(proxyBeanMethods = false)
@EnableMethodSecurity
@Profile("!migrate-platform")
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
class MethodAuthorizationConfig {

	@Bean
	@Role(BeanDefinition.ROLE_INFRASTRUCTURE)
	static Advisor tenantPermissionAdvisor(org.springframework.beans.factory.ObjectProvider<AccessService> accessService) {
		AuthorizationManagerBeforeMethodInterceptor interceptor = new AuthorizationManagerBeforeMethodInterceptor(
				new AnnotationMatchingPointcut(null, RequireTenantPermission.class, true),
				new LazyAuthorizationManager(() -> new TenantPermissionAuthorizationManager(accessService.getObject())));
		interceptor.setOrder(AuthorizationInterceptorsOrder.PRE_AUTHORIZE.getOrder());
		return interceptor;
	}

	@Bean
	@Role(BeanDefinition.ROLE_INFRASTRUCTURE)
	static Advisor platformPermissionAdvisor(org.springframework.beans.factory.ObjectProvider<AccessService> accessService,
			org.springframework.beans.factory.ObjectProvider<MfaService> mfaService,
			org.springframework.beans.factory.ObjectProvider<AuthProperties> properties) {
		AuthorizationManagerBeforeMethodInterceptor interceptor = new AuthorizationManagerBeforeMethodInterceptor(
				new AnnotationMatchingPointcut(null, RequirePlatformPermission.class, true),
				new LazyAuthorizationManager(() -> new PlatformPermissionAuthorizationManager(accessService.getObject(), mfaService.getObject(),
						properties.getObject().requirePlatformMfa())));
		interceptor.setOrder(AuthorizationInterceptorsOrder.PRE_AUTHORIZE.getOrder());
		return interceptor;
	}

}
