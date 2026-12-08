package com.classos.identity.membership;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.RequestMappingInfo;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

import com.classos.security.RequirePlatformPermission;
import com.classos.security.RequireTenantPermission;
import com.classos.support.AbstractIntegrationTest;

/**
 * Chốt chặn kiến trúc: quên gắn kiểm quyền trên một endpoint mới thì build đỏ.
 * Mọi handler dưới /api/v1 phải thuộc đúng một nhóm: /auth (đã xác thực, dữ liệu của chính mình),
 * /tenants/{tenantId} (bắt buộc @RequireTenantPermission) hoặc /platform (bắt buộc @RequirePlatformPermission).
 */
class AuthorizationCoverageIT extends AbstractIntegrationTest {

	private static final String TENANT_PREFIX = "/api/v1/tenants/{tenantId}/";
	private static final String PLATFORM_PREFIX = "/api/v1/platform/";
	private static final String AUTH_PREFIX = "/api/v1/auth/";

	// Có thêm một HandlerMapping của actuator, nên chỉ định rõ bean của Spring MVC.
	@Autowired
	@Qualifier("requestMappingHandlerMapping")
	private RequestMappingHandlerMapping handlerMapping;

	@Test
	@DisplayName("Mọi endpoint /api/v1 thuộc đúng một nhóm và có kiểm quyền tương ứng")
	void shouldRequirePermissionOnEveryApiEndpoint() {
		List<String> violations = new ArrayList<>();
		int checked = 0;

		for (var entry : handlerMapping.getHandlerMethods().entrySet()) {
			RequestMappingInfo info = entry.getKey();
			HandlerMethod handler = entry.getValue();
			Set<String> patterns = info.getPathPatternsCondition().getPatternValues();
			for (String pattern : patterns) {
				if (!pattern.startsWith("/api/v1/")) {
					continue;
				}
				checked++;
				Method method = handler.getMethod();
				String where = pattern + " -> " + method;
				if (pattern.startsWith(TENANT_PREFIX)) {
					if (!AnnotatedElementUtils.hasAnnotation(method, RequireTenantPermission.class)) {
						violations.add("Thiếu @RequireTenantPermission: " + where);
					}
					if (!Modifier.isPublic(method.getModifiers())) {
						violations.add("Handler phải public để được kiểm quyền: " + where);
					}
					if (!hasTenantIdPathVariable(method)) {
						violations.add("Thiếu @PathVariable(\"tenantId\") UUID: " + where);
					}
				}
				else if (pattern.startsWith(PLATFORM_PREFIX)) {
					if (!AnnotatedElementUtils.hasAnnotation(method, RequirePlatformPermission.class)) {
						violations.add("Thiếu @RequirePlatformPermission: " + where);
					}
					if (!Modifier.isPublic(method.getModifiers())) {
						violations.add("Handler phải public để được kiểm quyền: " + where);
					}
				}
				// Báo lỗi giao diện: ai đã đăng nhập cũng gọi được, không đọc được gì.
				else if (!pattern.startsWith(AUTH_PREFIX) && !pattern.equals("/api/v1/client-errors")) {
					violations.add("Đường dẫn không thuộc nhóm nào (/auth, /tenants/{tenantId}, /platform): " + where);
				}
			}
		}

		assertThat(checked).as("số endpoint /api/v1 đã kiểm tra").isGreaterThan(5);
		assertThat(violations).isEmpty();
	}

	@Test
	@DisplayName("Endpoint /tenants chỉ dùng {tenantId} làm biến tổ chức, không có biến kiểu khác như {schema}")
	void shouldNotExposeTenantSchemaInPaths() {
		List<String> paths = handlerMapping.getHandlerMethods().keySet().stream()
				.flatMap(info -> info.getPathPatternsCondition().getPatternValues().stream())
				.filter(path -> path.contains("schema"))
				.toList();

		assertThat(paths).isEmpty();
	}

	private static boolean hasTenantIdPathVariable(Method method) {
		return java.util.Arrays.stream(method.getParameters()).anyMatch(parameter -> {
			PathVariable pathVariable = parameter.getAnnotation(PathVariable.class);
			return pathVariable != null && parameter.getType() == UUID.class
					&& ("tenantId".equals(pathVariable.value()) || "tenantId".equals(pathVariable.name()));
		});
	}

}
