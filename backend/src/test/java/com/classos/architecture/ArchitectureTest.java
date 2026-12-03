package com.classos.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;

/**
 * Bảo vệ hướng phụ thuộc giữa các module (TASK-011B, ADR-018). Chỉ quét mã production (không quét test, vì test có
 * mapper/service thăm dò). Quy tắc được thêm dần cùng từng bước refactor, khi chúng trở thành đúng; không tắt quy tắc nào.
 */
class ArchitectureTest {

	private static JavaClasses classes;

	@BeforeAll
	static void importProductionClasses() {
		classes = new ClassFileImporter()
				.withImportOption(new ImportOption.DoNotIncludeTests())
				.importPackages("com.classos");
	}

	@Test
	@DisplayName("common không phụ thuộc module nào khác (không chứa nghiệp vụ)")
	void shouldKeepCommonIndependentOfOtherModules() {
		noClasses().that().resideInAPackage("com.classos.common..")
				.should().dependOnClassesThat().resideInAnyPackage(
						"com.classos.identity..", "com.classos.security..", "com.classos.tenancy..",
						"com.classos.audit..", "com.classos.platform..", "com.classos.management..",
						"com.classos.learning..")
				.check(classes);
	}

	@Test
	@DisplayName("Nền và platform không phụ thuộc management hoặc learning; management không phụ thuộc learning")
	void shouldNotDependUpwardOnPortals() {
		noClasses().that().resideInAnyPackage(
						"com.classos.common..", "com.classos.identity..", "com.classos.security..",
						"com.classos.tenancy..", "com.classos.audit..", "com.classos.platform..")
				.should().dependOnClassesThat().resideInAnyPackage("com.classos.management..", "com.classos.learning..")
				.allowEmptyShould(true)
				.check(classes);
		noClasses().that().resideInAPackage("com.classos.management..")
				.should().dependOnClassesThat().resideInAPackage("com.classos.learning..")
				.allowEmptyShould(true)
				.check(classes);
	}

	@Test
	@DisplayName("Controller không gọi thẳng Mapper (đi qua service)")
	void shouldNotCallMappersFromControllers() {
		noClasses().that().haveSimpleNameEndingWith("Controller")
				.should().dependOnClassesThat().haveSimpleNameEndingWith("Mapper")
				.check(classes);
	}

	@Test
	@DisplayName("audit chỉ phụ thuộc common (ghi sự kiện, không biết nghiệp vụ nào)")
	void shouldKeepAuditDependingOnCommonOnly() {
		noClasses().that().resideInAPackage("com.classos.audit..")
				.should().dependOnClassesThat().resideInAnyPackage(
						"com.classos.identity..", "com.classos.security..", "com.classos.tenancy..",
						"com.classos.platform..", "com.classos.management..", "com.classos.learning..")
				.check(classes);
	}

	@Test
	@DisplayName("tenancy không phụ thuộc platform (registry tenant nằm trong tenancy; platform dùng lại nó)")
	void shouldKeepTenancyIndependentOfPlatform() {
		noClasses().that().resideInAPackage("com.classos.tenancy..")
				.should().dependOnClassesThat().resideInAPackage("com.classos.platform..")
				.check(classes);
	}

	@Test
	@DisplayName("Các package con của platform không có vòng phụ thuộc")
	void shouldHaveNoCyclesBetweenPlatformPackages() {
		slices().matching("com.classos.platform.(*)..").should().beFreeOfCycles().check(classes);
	}

}
