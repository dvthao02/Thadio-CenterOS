package com.classos.tenancy;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Hàng rào kiến trúc: mọi bean trong {@code com.classos.management} và {@code com.classos.learning} làm việc với dữ liệu tenant, nên mọi {@code @Transactional}
 * ở đó phải dùng {@code tenantTransactionManager}. Dùng nhầm transaction manager mặc định hoặc của platform sẽ bị chặn ngay.
 */
class TenantTransactionGuardTest {

	@Test
	@DisplayName("Mọi @Transactional trong management và learning đều chỉ định tenantTransactionManager")
	void shouldRequireTenantTransactionManagerInModules() throws ClassNotFoundException {
		ClassPathScanningCandidateComponentProvider scanner = new ClassPathScanningCandidateComponentProvider(false);
		scanner.addIncludeFilter(new AnnotationTypeFilter(Component.class));

		List<String> violations = new ArrayList<>();
		int scanned = 0;
		for (BeanDefinition definition : candidates(scanner)) {
			Class<?> type = Class.forName(definition.getBeanClassName());
			scanned++;
			check(type, type.getName(), violations);
			for (Method method : type.getDeclaredMethods()) {
				check(method, type.getName() + "#" + method.getName(), violations);
			}
		}

		assertThat(scanned).as("phải quét được ít nhất một bean tenant (probe trong test)").isPositive();
		assertThat(violations).isEmpty();
	}

	private static java.util.Set<BeanDefinition> candidates(ClassPathScanningCandidateComponentProvider scanner) {
		java.util.Set<BeanDefinition> all = new java.util.LinkedHashSet<>();
		all.addAll(scanner.findCandidateComponents("com.classos.management"));
		all.addAll(scanner.findCandidateComponents("com.classos.learning"));
		return all;
	}

	private static void check(java.lang.reflect.AnnotatedElement element, String where, List<String> violations) {
		Transactional transactional = AnnotatedElementUtils.findMergedAnnotation(element, Transactional.class);
		if (transactional != null && !"tenantTransactionManager".equals(transactional.transactionManager())) {
			violations.add(where + " dùng transactionManager=\"" + transactional.transactionManager() + "\"");
		}
	}

}
