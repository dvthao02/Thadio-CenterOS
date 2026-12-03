package com.classos.security;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import com.classos.identity.access.Permission;

/** Bắt buộc trên mọi handler dưới {@code /api/v1/platform/...}. Handler phải là {@code public}. */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface RequirePlatformPermission {

	Permission value();

}
