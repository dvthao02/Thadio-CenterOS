package com.classos.architecture;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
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
	@DisplayName("tenancy chỉ phụ thuộc common (identity đọc context tenant qua TenantScoped, không ngược lại)")
	void shouldKeepTenancyDependingOnCommonOnly() {
		noClasses().that().resideInAPackage("com.classos.tenancy..")
				.should().dependOnClassesThat().resideInAnyPackage(
						"com.classos.identity..", "com.classos.security..", "com.classos.audit..",
						"com.classos.platform..", "com.classos.management..", "com.classos.learning..")
				.check(classes);
	}

	@Test
	@DisplayName("identity chỉ dùng common, audit và tenancy (không biết security hay các cổng)")
	void shouldKeepIdentityBelowSecurityAndPortals() {
		noClasses().that().resideInAPackage("com.classos.identity..")
				.should().dependOnClassesThat().resideInAnyPackage(
						"com.classos.security..", "com.classos.platform..", "com.classos.management..",
						"com.classos.learning..")
				.check(classes);
	}

	@Test
	@DisplayName("security chỉ dùng common và identity (không biết platform hay các cổng)")
	void shouldKeepSecurityBelowPortals() {
		noClasses().that().resideInAPackage("com.classos.security..")
				.should().dependOnClassesThat().resideInAnyPackage(
						"com.classos.platform..", "com.classos.management..", "com.classos.learning..")
				.check(classes);
	}

	@Test
	@DisplayName("management và learning không phụ thuộc platform; learning không chạm Mapper của management")
	void shouldKeepTenantPortalsApartFromPlatform() {
		noClasses().that().resideInAnyPackage("com.classos.management..", "com.classos.learning..")
				.should().dependOnClassesThat().resideInAPackage("com.classos.platform..")
				.allowEmptyShould(true)
				.check(classes);
		noClasses().that().resideInAPackage("com.classos.learning..")
				.should().dependOnClassesThat().haveSimpleNameEndingWith("Mapper")
				.andShould().dependOnClassesThat().resideInAPackage("com.classos.management..")
				.allowEmptyShould(true)
				.check(classes);
	}

	@Test
	@DisplayName("Các module cấp cao (common, tenancy, audit, identity, security, platform...) không có vòng phụ thuộc")
	void shouldHaveNoCyclesBetweenModules() {
		slices().matching("com.classos.(*)..").should().beFreeOfCycles().check(classes);
	}

	@Test
	@DisplayName("Các package con của identity không có vòng phụ thuộc")
	void shouldHaveNoCyclesBetweenIdentityPackages() {
		slices().matching("com.classos.identity.(*)..").should().beFreeOfCycles().check(classes);
	}

	@Test
	@DisplayName("Mỗi @Mapper nằm trong đúng một nhóm quét: platform-schema hoặc tenant-schema")
	void shouldPlaceEveryMapperInAScannedPackage() {
		classes().that().areAnnotatedWith(org.apache.ibatis.annotations.Mapper.class)
				.should().resideInAnyPackage(
						"com.classos.platform..", "com.classos.audit..", "com.classos.tenancy.registry..",
						"com.classos.identity..", "com.classos.management..", "com.classos.learning..")
				.check(classes);
	}

	@Test
	@DisplayName("Các package con của platform không có vòng phụ thuộc")
	void shouldHaveNoCyclesBetweenPlatformPackages() {
		slices().matching("com.classos.platform.(*)..").should().beFreeOfCycles().check(classes);
	}

	@Test
	@DisplayName("Mã nghiệp vụ tenant chỉ chạm DB qua mapper XML: không DataSource/JDBC/SqlSession, không SQL bằng annotation hay Provider (review TASK-012, ADR-019)")
	void shouldKeepTenantBusinessCodeOnXmlMappersOnly() {
		noClasses().that().resideInAnyPackage("com.classos.management..", "com.classos.learning..")
				.should().dependOnClassesThat().haveFullyQualifiedName("javax.sql.DataSource")
				.orShould().dependOnClassesThat().resideInAnyPackage(
						"java.sql..", "org.springframework.jdbc..", "org.mybatis.spring..", "org.apache.ibatis.session..", "org.apache.ibatis.jdbc..")
				.orShould().dependOnClassesThat().haveFullyQualifiedName("org.apache.ibatis.annotations.Select")
				.orShould().dependOnClassesThat().haveFullyQualifiedName("org.apache.ibatis.annotations.Insert")
				.orShould().dependOnClassesThat().haveFullyQualifiedName("org.apache.ibatis.annotations.Update")
				.orShould().dependOnClassesThat().haveFullyQualifiedName("org.apache.ibatis.annotations.Delete")
				.orShould().dependOnClassesThat().haveSimpleNameEndingWith("Provider")
				.allowEmptyShould(true)
				.because("SQL tenant phải nằm trong mapper XML đã bị TenantMapperSqlGuardTest kiểm tra; schema không phải ranh giới cứng")
				.check(classes);
	}

}
