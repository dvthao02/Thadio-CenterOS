package com.classos.support.probe;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.classos.identity.access.AccessContext;
import com.classos.identity.access.Permission;
import com.classos.security.RequirePlatformPermission;
import com.classos.security.RequireTenantPermission;

import jakarta.servlet.http.HttpServletRequest;

/**
 * Controller thăm dò CHỈ nằm trong thư mục test (không vào bản chạy thật): giúp kiểm thử cơ chế kiểm quyền
 * qua HTTP thật trước khi có endpoint nghiệp vụ.
 */
@RestController
@RequestMapping("/api/v1")
public class ProbeController {

	@GetMapping("/tenants/{tenantId}/probe/students")
	@RequireTenantPermission(Permission.STUDENT_READ)
	public Map<String, Object> readStudents(@PathVariable("tenantId") UUID tenantId, HttpServletRequest request) {
		return describe(request);
	}

	@PostMapping("/tenants/{tenantId}/probe/payments")
	@RequireTenantPermission(Permission.PAYMENT_RECORD)
	public Map<String, Object> recordPayment(@PathVariable("tenantId") UUID tenantId, HttpServletRequest request) {
		return describe(request);
	}

	@GetMapping("/tenants/{tenantId}/probe/parent")
	@RequireTenantPermission(Permission.PARENT_READ)
	public Map<String, Object> parentView(@PathVariable("tenantId") UUID tenantId, HttpServletRequest request) {
		return describe(request);
	}

	@GetMapping("/platform/probe/tenants")
	@RequirePlatformPermission(Permission.PLATFORM_TENANT_READ)
	public Map<String, Object> platformTenants() {
		return Map.of("ok", true);
	}

	private static Map<String, Object> describe(HttpServletRequest request) {
		AccessContext context = (AccessContext) request.getAttribute(AccessContext.REQUEST_ATTRIBUTE);
		List<String> roles = context.roles().stream().sorted().toList();
		List<String> scopes = context.dataScopes().stream().map(Enum::name).sorted().toList();
		return Map.of("tenantId", context.tenantId().toString(), "roles", roles, "dataScopes", scopes);
	}

}
