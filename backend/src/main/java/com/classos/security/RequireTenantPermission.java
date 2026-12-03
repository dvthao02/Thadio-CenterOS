package com.classos.security;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import com.classos.identity.access.Permission;

/**
 * Bắt buộc trên mọi handler dưới {@code /api/v1/tenants/{tenantId}/...} (có test chốt chặn).
 * Handler phải là {@code public} và có tham số {@code @PathVariable("tenantId") UUID tenantId}.
 * Kết quả: không có membership ACTIVE thì 404, tenant không ACTIVE thì 403 TENANT_UNAVAILABLE, thiếu permission thì 403.
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface RequireTenantPermission {

	Permission value();

}
